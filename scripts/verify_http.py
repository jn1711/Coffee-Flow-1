#!/usr/bin/env python3
"""Verify a freshly started app and the local mock; capture actual HTTP evidence."""
import os
import json
import time
import urllib.request
import urllib.error
from pathlib import Path
BASE = 'http://127.0.0.1:8080'
MOCK = 'http://127.0.0.1:8091'
records = []

# Authenticate outside the evidence recorder so credentials and tokens stay out of its output.
login = urllib.request.Request(BASE + '/api/auth/login', method='POST',
    headers={'Content-Type': 'application/json'},
    data=json.dumps({'username': 'admin', 'password': os.environ['ADMIN_PASSWORD']}).encode())
with urllib.request.urlopen(login, timeout=10) as response:
    bearer = 'Bearer ' + json.load(response)['accessToken']

def request(path, data=None, status=200, base=BASE, raw=None):
    payload = json.dumps(data).encode() if data is not None else raw
    req = urllib.request.Request(base + path, data=payload,
        headers={'Content-Type': 'application/json'} if payload is not None else {})
    if base == BASE and (path.startswith('/api/') or path.startswith('/orders')):
        req.add_header('Authorization', bearer)
    start = time.monotonic()
    try:
        response = urllib.request.urlopen(req, timeout=20)
    except urllib.error.HTTPError as error:
        response = error
    body = response.read().decode()
    record = {'method': req.get_method(), 'url': req.full_url, 'status': response.status,
              'headers': dict(response.headers), 'body': body, 'seconds': round(time.monotonic()-start, 3)}
    records.append(record)
    assert response.status == status, record
    return record

def problem(path, code, status, data=None, raw=None):
    response = request(path, data, status, raw=raw)
    assert response['headers']['Content-Type'].startswith('application/problem+json'), response
    body = json.loads(response['body'])
    assert set(('type','title','status','detail','instance','code')) <= body.keys(), body
    assert body['code'] == code and body['status'] == status and body['instance'] == path, body
    return response

def mode(value):
    request('/__admin/mode', {'mode': value}, base=MOCK)

def calls():
    return json.loads(request('/__admin/stats', base=MOCK)['body'])['calls']

def order(version, drink, expected='READY'):
    response = request('/'+version+'/orders', {'customerId':'C1','drink':drink}, 202)
    id = json.loads(response['body'])['orderId'] if version == 'api/v2' else response['body']
    result = request('/api/v1/orders/'+id)
    assert result['body'] == expected
    assert result['headers']['Deprecation'] == '@1796601600'
    assert result['headers']['Sunset'] == 'Mon, 07 Jun 2027 00:00:00 GMT'
    assert result['headers']['Link'] == '</api/v2/orders/'+id+'>; rel="successor-version"'
    v2 = request('/api/v2/orders/'+id)
    assert json.loads(v2['body']) == {'orderId':id,'customerId':'C1','drink':drink,'status':expected}
    assert not any(key in v2['headers'] for key in ('Deprecation','Sunset','Link'))
    return id

request('/swagger-ui.html')  # urllib follows redirect; direct redirect recorded separately via curl.
request('/swagger-ui/index.html')
request('/v3/api-docs')
for version in ('v1','v2'):
    response = request('/v3/api-docs/'+version)
    doc = json.loads(response['body'])
    assert all(path.startswith('/api/'+version+'/') for path in doc['paths'])
    assert '/api/'+version+'/orders/{id}' in doc['paths']
    Path('docs/openapi-'+version+'.json').write_text(response['body'])
order('api/v1','LATTE')
order('api/v2','ESPRESSO')
order('api/v1','LATTE')
order('api/v1','LATTE','REJECTED')
problem('/api/v2/orders/missing','ORDER_NOT_FOUND',404)
problem('/api/v2/orders','VALIDATION_FAILED',400,{})
problem('/api/v2/orders','INVALID_DRINK',400,{'customerId':'C1','drink':'UNKNOWN'})
problem('/api/v1/orders','VALIDATION_FAILED',400,raw=b'{')
request('/orders/missing',status=404)
mode('normal')
result = json.loads(request('/api/v2/suppliers/ingredients/beans')['body'])
assert result == {'ingredientCode':'beans','availableQuantity':1000,'unit':'g'}
problem('/api/v2/suppliers/ingredients/missing','SUPPLIER_INGREDIENT_NOT_FOUND',404)
mode('recover')
request('/api/v2/suppliers/ingredients/beans')
assert calls() == 2
mode('timeout')
problem('/api/v2/suppliers/ingredients/beans','SUPPLIER_UNAVAILABLE',503)
assert calls() == 3
mode('down')
for _ in range(12):
    problem('/api/v2/suppliers/ingredients/beans','SUPPLIER_UNAVAILABLE',503)
count = calls()
problem('/api/v2/suppliers/ingredients/beans','SUPPLIER_UNAVAILABLE',503)
assert calls() == count  # OPEN prevents any further HTTP.
# Legacy order remains usable during supplier outage.
response = request('/orders',{'customerId':'C1','drink':'ESPRESSO'},202)
assert request('/orders/'+response['body'])['body'] == 'READY'
order('api/v2','ESPRESSO')  # Fifth prepared drink of C1, loyalty is visible in app log.
mode('normal')
time.sleep(31)
for _ in range(3):
    request('/api/v2/suppliers/ingredients/beans')
assert calls() == 3
out=Path('docs/evidence/http-verification.json')
out.write_text(json.dumps({'result':'PASS','requests':records}, ensure_ascii=False, indent=2))
print('PASS:',len(records),'HTTP requests; retry, timeout, OPEN suppression, HALF_OPEN recovery, legacy, v1/v2, errors, Swagger, exports')
