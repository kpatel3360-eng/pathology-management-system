"""Manually populate the local assessment demo using its existing Spring Boot REST API."""
import argparse
import json
import os
import tempfile
from contextlib import contextmanager
from pathlib import Path
from urllib.request import ProxyHandler, Request, build_opener


HTTP = build_opener(ProxyHandler({}))
TESTS = [
    ("Complete Blood Count (CBC)", "CBC001", "Whole Blood", "Hb: 13\u201317 g/dL", 450),
    ("Blood Glucose", "GLU001", "Blood", "70\u2013140 mg/dL", 150),
    ("Lipid Profile", "LIP001", "Serum", "Total Cholesterol: Below 200 mg/dL", 600),
    ("Thyroid Profile (TSH)", "THY001", "Serum", "0.4\u20134.0 mIU/L", 550),
    ("Liver Function Test", "LFT001", "Serum", "SGPT: 7\u201356 U/L", 500),
    ("Kidney Function Test", "KFT001", "Serum", "Creatinine: 0.7\u20131.3 mg/dL", 650),
    ("Vitamin D", "VIT001", "Serum", "30\u2013100 ng/mL", 800),
    ("Vitamin B12", "B12001", "Serum", "200\u2013900 pg/mL", 700),
    ("HbA1c", "HBA001", "Whole Blood", "Below 5.7%", 400),
    ("Urine Routine", "UR001", "Urine", "As per laboratory reference", 200),
]
# Fictional patients with synthetic NANP 555-01xx demonstration phone numbers.
PATIENTS = [
    ("Rohan Mehta", "+12025550111", "GLU001"),
    ("Diya Shah", "+12025550112", "THY001"),
    ("Mira Joshi", "+12025550113", "VIT001"),
    ("Anaya Desai", "+12025550114", "CBC001"),
    ("Kabir Rao", "+12025550115", "LIP001"),
    ("Isha Kulkarni", "+12025550116", "LFT001"),
    ("Arjun Nair", "+12025550117", "KFT001"),
    ("Dev Malhotra", "+12025550118", "B12001"),
    ("Neha Verma", "+12025550119", "HBA001"),
    ("Vikram Iyer", "+12025550120", "UR001"),
    ("Sanya Kapoor", "+12025550121", "CBC001"),
]
REPORTS = {
    ("Rohan Mehta", "+12025550111", "GLU001"): (
        "96 mg/dL",
        "Fasting sample received on time. Internal QC within control limits.",
    ),
    ("Diya Shah", "+12025550112", "THY001"): (
        "2.1 mIU/L",
        "Serum specimen processed on immunoassay analyzer. Values verified before release.",
    ),
    ("Mira Joshi", "+12025550113", "VIT001"): (
        "38 ng/mL",
        "Clear serum sample analyzed without hemolysis. Result reviewed against reference range.",
    ),
}


def api(base, path, data=None):
    payload = None if data is None else json.dumps(data).encode()
    req = Request(base + path, data=payload, headers={"Content-Type": "application/json"})
    with HTTP.open(req, timeout=15) as response:
        return json.load(response)


@contextmanager
def single_writer():
    with (Path(tempfile.gettempdir()) / "equilym-demo-seed.lock").open("a+b") as handle:
        handle.seek(0)
        if os.name == "nt":
            import msvcrt
            msvcrt.locking(handle.fileno(), msvcrt.LK_NBLCK, 1)
        else:
            import fcntl
            fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
        yield


def seed(base):
    today = api(base, "/lab-date")["today"]
    catalogue = {t["code"].upper(): t for t in api(base, "/tests")}
    daily = api(base, "/orders/today")
    created_tests = created_orders = created_results = 0

    for name, code, sample, reference, price in TESTS:
        if code.upper() not in catalogue:
            catalogue[code.upper()] = api(base, "/tests", {
                "name": name,
                "code": code,
                "sampleType": sample,
                "normalRange": reference,
                "price": price,
            })
            created_tests += 1

    for name, phone, code in PATIENTS:
        test_id = catalogue[code]["id"]
        matches = [o for o in daily if (o["patientName"], o["phone"], o["test"]["id"], o["orderDate"])
                   == (name, phone, test_id, today)]
        if matches:
            order = matches[0]
        else:
            order = api(base, "/orders", {"patientName": name, "phone": phone, "testId": test_id, "orderDate": today})
            created_orders += 1

        report = REPORTS.get((name, phone, code))
        if report and order["status"] == "PENDING":
            value, note = report
            api(base, f"/orders/{order['id']}/result", {"resultValue": value, "technicianNotes": note})
            created_results += 1

    print(f"{today}: created {created_tests} tests, {created_orders} orders, {created_results} results.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="http://127.0.0.1:8080")
    args = parser.parse_args()
    with single_writer():
        seed(args.base.rstrip("/") + "/api")
