"""Exercise the live HTTP API on a disposable lab database. Uses only Python's standard library."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import date, timedelta
import json
from urllib.error import HTTPError
from urllib.request import ProxyHandler, Request, build_opener
from uuid import uuid4

HTTP = build_opener(ProxyHandler({}))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base", default="http://127.0.0.1:8080")
    args = parser.parse_args()
    base = args.base.rstrip("/") + "/api"
    token = uuid4().hex[:10]
    checks = []

    def call(method, path, body=None):
        payload = None if body is None else json.dumps(body).encode()
        req = Request(base + path, data=payload, method=method,
                      headers={"Content-Type": "application/json"})
        try:
            response = HTTP.open(req, timeout=15)
        except HTTPError as ex:
            response = ex
        with response:
            raw = response.read()
            return response.status, json.loads(raw) if raw else None

    def expect(method, path, status, body=None):
        actual, data = call(method, path, body)
        assert actual == status, (method, path, actual, data)
        checks.append((method, path, status))
        return data

    today = expect("GET", "/lab-date", 200)["today"]
    yesterday = str(date.fromisoformat(today) - timedelta(days=1))
    test = dict(name="QA assay " + token, code=token, sampleType="Serum", normalRange="Reference text", price=125.50)
    record = expect("POST", "/tests", 201, test)
    test_path = "/tests/" + str(record["id"])
    expect("POST", "/tests", 409, {**test, "code": token.upper()})
    expect("POST", "/tests", 400, {**test, "name": " "})
    expect("POST", "/tests", 400, {**test, "price": -1})
    edited = expect("PUT", test_path, 200, {**test, "price": 130})
    assert edited["price"] == 130
    assert any(t["id"] == record["id"] for t in expect("GET", "/tests?name=" + token.upper(), 200))
    spare = expect("POST", "/tests", 201, {**test, "code": token + "X"})
    expect("DELETE", "/tests/" + str(spare["id"]), 204)
    order = dict(patientName="Demo Patient", phone="0000000000", testId=record["id"], orderDate=today)
    expect("POST", "/orders", 400, {**order, "phone": "abc"})
    expect("POST", "/orders", 400, {**order, "orderDate": "bad-date"})
    expect("POST", "/orders", 404, {**order, "testId": 9223372036854775807})
    new = expect("POST", "/orders", 201, order)
    old = expect("POST", "/orders", 201, {**order, "orderDate": yesterday})
    assert new["orderNumber"] != old["orderNumber"]
    orders = expect("GET", "/orders/today", 200)
    ids = {o["id"] for o in orders}
    assert new["id"] in ids and old["id"] not in ids
    expect("DELETE", test_path, 409)
    path = "/orders/" + str(new["id"])
    pending = expect("GET", path, 200)
    assert pending["status"] == "PENDING" and pending["test"]["id"] == record["id"]
    assert pending["patientName"] == order["patientName"] and pending["phone"] == order["phone"]
    assert old["id"] in {o["id"] for o in expect("GET", "/orders?status=PENDING", 200)}
    assert {new["id"], old["id"]}.issubset({o["id"] for o in expect("GET", "/orders", 200)})
    expect("GET", path + "/result", 404)
    expect("GET", path + "/report", 409)
    result = dict(resultValue="Demo value", technicianNotes="Synthetic QA observation")
    expect("POST", path + "/result", 400, {**result, "resultValue": " "})
    assert expect("GET", path, 200)["status"] == "PENDING"

    with ThreadPoolExecutor(max_workers=2) as pool:
        replies = list(pool.map(lambda _: call("POST", path + "/result", result), range(2)))
    assert sorted(code for code, _ in replies) == [201, 409], replies
    expect("POST", path + "/result", 409, {**result, "resultValue":"Second entry"})
    saved = expect("GET", path + "/result", 200)
    assert saved["resultValue"] == result["resultValue"] and saved["technicianNotes"] == result["technicianNotes"]
    assert expect("GET", path, 200)["status"] == "COMPLETED"
    assert new["id"] in {o["id"] for o in expect("GET", "/orders?status=COMPLETED", 200)}
    assert new["id"] not in {o["id"] for o in expect("GET", "/orders?status=PENDING", 200)}

    pdf_req = Request(base + path + "/report", method="GET")
    with HTTP.open(pdf_req, timeout=15) as pdf_resp:
        assert pdf_resp.status == 200
        assert "application/pdf" in pdf_resp.headers.get("Content-Type", "")
        assert new["orderNumber"] in pdf_resp.headers.get("Content-Disposition", "")
        pdf_bytes = pdf_resp.read()
        assert pdf_bytes.startswith(b"%PDF-"), pdf_bytes[:16]
    checks.append(("GET", path + "/report", 200))
    print(f"PASS: {len(checks)} HTTP checks plus two concurrent completion requests. Verified {new['orderNumber']}.")


if __name__ == "__main__":
    main()
