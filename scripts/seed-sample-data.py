#!/usr/bin/env python3
"""Loads sample candidates through the API, 5 per request (the API's limit).

Usage: python3 scripts/seed-sample-data.py [base-url]
The data is fictitious.
"""
import json
import sys
import urllib.request

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080/recruitcrm/v1"

FIRST = ["Priya", "Arun", "Meera", "Karthik", "Divya", "Rahul", "Anita", "Vikram", "Sneha", "Suresh",
         "Lakshmi", "Naveen", "Pooja", "Ganesh", "Kavya", "Rohit", "Deepa", "Manoj", "Nisha", "Ajay",
         "Swathi", "Harish", "Revathi", "Sanjay", "Aishwarya", "Praveen", "Shalini", "Dinesh", "Bhavana", "Ramesh"]
LAST = ["Raman", "Kumar", "Nair", "Subramanian", "Menon", "Sharma", "Iyer", "Reddy", "Pillai", "Babu"]
CITIES = [("Chennai", "IN"), ("Bengaluru", "IN"), ("Hyderabad", "IN"), ("Pune", "IN"), ("Mumbai", "IN"), ("Coimbatore", "IN")]
ROLES = [("Software Engineer", [7, 12, 45]), ("Senior Software Engineer", [7, 12, 52, 49]), ("Frontend Developer", [31, 26, 23, 24]),
         ("Full Stack Developer", [31, 26, 16, 40]), ("Data Engineer", [6, 37, 52, 46]), ("DevOps Engineer", [49, 50, 51, 54]),
         ("QA Engineer", [7, 58, 59, 60]), ("Backend Developer", [4, 38, 41, 35]), ("Mobile Developer", [8, 66, 67, 68]),
         ("Engineering Manager", [61, 71, 72, 36])]
COMPANIES = ["Example Tech", "Sample Systems", "Demo Labs", "Acme Software", "Northwind Digital"]
STATUSES = ["ACTIVE", "ACTIVE", "ACTIVE", "PLACED", "BLACKLISTED"]

opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))  # call localhost directly


def candidate(i):
    first, last = FIRST[i % len(FIRST)], LAST[(i * 3) % len(LAST)]
    city, country = CITIES[i % len(CITIES)]
    title, skills = ROLES[i % len(ROLES)]
    months = 12 + (i * 7) % 150
    ctc = 600000 + months * 15000
    return {
        "first_name": first,
        "last_name": last,
        "email": f"{first}.{last}{i}@example.com".lower(),
        "mobile_no": f"+9198000{10000 + i}",
        "city": city,
        "country": country,
        "skills": [{"id": s} for s in skills],
        "summary": f"{title} with {months // 12} years of experience.",
        "current_title": title,
        "current_company": COMPANIES[i % len(COMPANIES)],
        "total_experience_months": months,
        "notice_period_days": [15, 30, 60, 90][i % 4],
        "status": STATUSES[i % len(STATUSES)],
        "current_ctc": {"amount": ctc, "currency": "INR", "duration": "year"},
        "expected_ctc": {"amount": int(ctc * 1.3), "currency": "INR", "duration": "year"},
        "linkedin_url": f"https://www.linkedin.com/in/{first}-{last}-{i}".lower(),
    }


created = failed = 0
for start in range(0, 30, 5):
    body = json.dumps({"candidates": [candidate(i) for i in range(start, start + 5)]}).encode()
    request = urllib.request.Request(BASE + "/candidates", data=body, headers={"Content-Type": "application/json"})
    try:
        response = opener.open(request, timeout=30)
        results = json.load(response)["candidates"]
    except urllib.error.HTTPError as e:
        results = json.load(e).get("candidates", [])
    created += sum(r["status"] == "success" for r in results)
    failed += sum(r["status"] != "success" for r in results)

print(f"created {created}, failed {failed}")
