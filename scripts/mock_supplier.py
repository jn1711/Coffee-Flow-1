#!/usr/bin/env python3
"""Loopback-only HTTP supplier mock, no third-party packages."""
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from threading import Lock
import json
import time

state = {"mode": "normal", "calls": 0}
lock = Lock()

class Handler(BaseHTTPRequestHandler):
    def respond(self, status, data):
        payload = json.dumps(data).encode()
        self.send_response(status)
        self.send_header('Content-Type', 'application/json')
        self.send_header('Content-Length', str(len(payload)))
        self.end_headers()
        try:
            self.wfile.write(payload)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def do_POST(self):
        if self.path != '/__admin/mode':
            return self.respond(404, {})
        try:
            data = json.loads(self.rfile.read(int(self.headers.get('Content-Length', 0))))
            mode = data['mode']
            if mode not in ('normal', 'down', 'error', 'timeout', 'missing', 'recover'):
                raise ValueError()
        except (ValueError, KeyError):
            return self.respond(400, {'error': 'invalid mode'})
        with lock:
            state.update(mode=mode, calls=0)
        self.respond(200, {'mode': mode})

    def do_GET(self):
        if self.path == '/__admin/stats':
            with lock:
                data = dict(state)
            return self.respond(200, data)
        if not self.path.startswith('/ingredients/'):
            return self.respond(404, {})
        name = self.path.removeprefix('/ingredients/')
        with lock:
            state['calls'] += 1
            count, mode = state['calls'], state['mode']
        if name == 'missing' or mode == 'missing':
            return self.respond(404, {})
        if name == 'error' or mode == 'error':
            return self.respond(500, {})
        if name == 'unavailable' or mode == 'down' or (mode == 'recover' and count == 1):
            return self.respond(503, {})
        if name == 'timeout' or mode == 'timeout':
            time.sleep(5)
        self.respond(200, {'ingredientCode': name, 'availableQuantity': 1000, 'unit': 'g', 'newField': 'unexpected'})

if __name__ == '__main__':
    ThreadingHTTPServer(('127.0.0.1', 8091), Handler).serve_forever()
