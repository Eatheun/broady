#!/usr/bin/env python3
"""A tile and weather server that misbehaves on request, for the proof run. Everything stays inside the job.

Ports: 8443 good certificate, 8444 expired, 8445 for another name, 8446 from an unknown CA. Each is a plain TCP relay in
front of the TLS server, so the raw bytes and connections are counted with TLS included. The fault comes from the files
tmode and wmode in the folder given; every request and connection is a line in server.jsonl there.
"""
import json, os, random, socket, ssl, struct, sys, threading, time, zlib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

D = sys.argv[1]
LOG = open(os.path.join(D, "server.jsonl"), "a", buffering=1)
LOCK = threading.Lock()


def log(**k):
    k["t"] = round(time.time(), 3)
    with LOCK:
        LOG.write(json.dumps(k) + "\n")


def read(name, default=""):
    try:
        with open(os.path.join(D, name)) as f:
            return f.read().strip()
    except OSError:
        return default


def chunk(kind, data):
    return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)


def png(size, shade, alpha=False):
    rnd = random.Random(size * 1000 + shade)
    rows = []
    for y in range(size):
        row = bytearray(b"\0")
        for x in range(size):
            edge = x < 3 or y < 3 or x >= size - 3 or y >= size - 3
            v = 40 if edge else shade + (rnd.randrange(12) if (x + y) % 3 == 0 else 0)
            row += bytes((v, v, v, 255 if (x or y) else 254)) if alpha else bytes((v, v, v))
        rows.append(bytes(row))
    head = struct.pack(">IIBBBBB", size, size, 8, 6 if alpha else 2, 0, 0, 0)
    return b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", head) + chunk(b"IDAT", zlib.compress(b"".join(rows), 6)) + chunk(b"IEND", b"")


def bomb(size):
    c = zlib.compressobj(9)
    row = b"\0" + b"\x55" * (size // 8)
    body = b"".join(c.compress(row) for _ in range(size)) + c.flush()
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 1, 0, 0, 0, 0))
            + chunk(b"IDAT", body) + chunk(b"IEND", b""))


TILES = {}
for name, size, alpha in (("256", 256, False), ("256a", 256, True), ("512", 512, False), ("1024", 1024, False)):
    TILES[name] = [png(size, s, alpha) for s in (120, 150)]
BOMB = {n: bomb(n) for n in (8192, 12000)}
HTML = b"<html><head><title>Sign in to WiFi</title></head><body>" + b"<p>Please sign in</p>" * 60 + b"</body></html>"


class H(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):
        pass

    def send(self, code, body, kind="image/png", **headers):
        self.send_response(code)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(body)))
        for k, v in headers.items():
            self.send_header(k.replace("_", "-"), v)
        self.end_headers()
        self.wfile.write(body)
        return len(body)

    def raw_head(self, kind, length=None):
        self.send_response(200)
        self.send_header("Content-Type", kind)
        if length is not None:
            self.send_header("Content-Length", str(length))
        self.send_header("Connection", "close")
        self.end_headers()
        self.close_connection = True

    def flood(self, limit, kind, length=None):
        self.raw_head(kind, length)
        block, n = b"\x89PNG" * 16384, 0
        while n < limit:
            self.wfile.write(block)
            n += len(block)
        return n

    def drip(self, kind):
        self.raw_head(kind)
        n = 0
        while n < 400:
            self.wfile.write(b"x")
            self.wfile.flush()
            n += 1
            time.sleep(3)
        return n

    def do_GET(self):
        t0, n, err = time.time(), 0, None
        tile = self.path.startswith("/t/") or self.path.startswith("/good/")
        mode = read("tmode" if tile else "wmode", "ok")
        if self.path.startswith("/good/"):
            mode = "ok"
        log(ev="start", port=self.server.server_port, path=self.path, mode=mode, ua=self.headers.get("User-Agent"),
            ims=self.headers.get("If-Modified-Since") or self.headers.get("If-None-Match"))
        try:
            n = self.tile(mode) if tile else self.weather(mode)
        except Exception as e:
            err = type(e).__name__
            self.close_connection = True
        log(ev="req", path=self.path, mode=mode, n=n, ms=int((time.time() - t0) * 1000), err=err)

    def tile(self, mode):
        x, y = [int(v) for v in self.path.split("?")[0].rsplit(".", 1)[0].split("/")[-2:]]
        i = (x + y) % 2
        body = TILES["256"][i]
        if mode in ("256a", "512", "1024"):
            return self.send(200, TILES[mode][i])
        if mode.startswith("slow"):
            time.sleep(float(mode[4:]))
            return self.send(200, body)
        if mode == "hang":
            time.sleep(60)
            raise TimeoutError()
        if mode == "halflen" or mode == "halfopen":
            self.raw_head("image/png", len(body) if mode == "halflen" else None)
            self.wfile.write(body[:len(body) // 2])
            return len(body) // 2
        if mode == "301ok":
            return self.send(301, b"moved", "text/plain", Location=self.path.replace("/t/", "/good/"))
        if mode == "301http":
            return self.send(301, HTML, "text/html", Location="http://10.0.2.2:8080/x.png")
        if mode == "301loop":
            return self.send(301, b"loop", "text/plain", Location=self.path)
        if mode == "429":
            return self.send(429, b"slow down", "text/plain", Retry_After="3600")
        if mode.startswith("west") and x < int(mode[4:]):
            return self.send(403, b"no", "text/plain")
        if mode in ("401", "403", "404", "500"):
            return self.send(int(mode), b"no", "text/plain")
        if mode == "json":
            return self.send(200, b'{"error":"bad key"}', "application/json")
        if mode == "portal":
            return self.send(200, HTML, "text/html")
        if mode == "empty":
            return self.send(200, b"")
        if mode == "damaged":
            b = bytearray(body)
            for k in range(len(b) // 3, len(b) // 3 + 200):
                b[k] ^= 0x5A
            return self.send(200, bytes(b))
        if mode == "endless":
            return self.flood(3 << 30, "image/png")
        if mode.startswith("big"):
            size = int(mode[3:]) << 20
            return self.flood(size, "image/png", size)
        if mode == "drip":
            return self.drip("image/png")
        if mode == "pour":
            self.raw_head("image/png")
            for n in range(300):
                self.wfile.write(b"\x89PNG" * 16384)
                time.sleep(0.5)
            return 300 * 65536
        if mode.startswith("bomb"):
            return self.send(200, BOMB[int(mode[4:])])
        if self.headers.get("If-Modified-Since"):
            self.send_response(304)
            self.end_headers()
            return 0
        return self.send(200, body)

    def weather(self, mode):
        if self.path.startswith("/city"):
            if mode.startswith("offcity"):
                return self.send(500, b"")
            return self.send(200, read("city", "Nearville").encode(), "text/plain")
        body = json.dumps({"latitude": 0, "current": {"temperature_2m": float(read("temp", "21")),
                                                     "weather_code": int(read("code", "0")), "is_day": 1}}).encode()
        if mode in ("500", "429", "404"):
            return self.send(int(mode), b"no", "text/plain", Retry_After="3600")
        if mode == "portal":
            return self.send(200, HTML, "text/html")
        if mode == "nulls":
            return self.send(200, b'{"current":{"temperature_2m":null,"weather_code":null}}', "application/json")
        if mode == "half":
            self.raw_head("application/json", len(body))
            self.wfile.write(body[:40])
            return 40
        if mode == "empty":
            return self.send(200, b"")
        if mode == "hang":
            time.sleep(60)
            raise TimeoutError()
        if mode == "drip":
            return self.drip("application/json")
        if mode == "endless":
            return self.flood(3 << 30, "application/json")
        return self.send(200, body, "application/json")


class S(ThreadingHTTPServer):
    daemon_threads = True

    def get_request(self):
        sock, addr = self.socket.accept()
        return sock, addr

    def finish_request(self, request, addr):
        request.settimeout(70)
        try:
            tls = self.ctx.wrap_socket(request, server_side=True)
        except Exception as e:
            log(ev="tlsfail", port=self.server_port, err=str(e)[:120])
            return
        self.RequestHandlerClass(tls, addr, self)
        try:
            tls.unwrap()
        except Exception:
            pass

    def handle_error(self, *a):
        pass


TOTAL = {"up": 0, "down": 0}


def pump(a, b, count, key):
    try:
        while True:
            d = a.recv(65536)
            if not d:
                break
            count[key] += len(d)
            with LOCK:
                TOTAL[key] += len(d)
            b.sendall(d)
    except OSError:
        pass
    for s in (a, b):
        try:
            s.shutdown(socket.SHUT_RDWR)
        except OSError:
            pass


def relay(front, back):
    ls = socket.socket()
    ls.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    ls.bind(("0.0.0.0", front))
    ls.listen(64)
    while True:
        c, _ = ls.accept()

        def run(c=c):
            count, t0 = {"up": 0, "down": 0}, time.time()
            s = socket.create_connection(("127.0.0.1", back))
            t = threading.Thread(target=pump, args=(c, s, count, "up"), daemon=True)
            t.start()
            pump(s, c, count, "down")
            t.join()
            log(ev="conn", port=front, up=count["up"], down=count["down"], ms=int((time.time() - t0) * 1000))
        threading.Thread(target=run, daemon=True).start()


for front, cert in ((8443, "good"), (8444, "expired"), (8445, "wrongname"), (8446, "unknown")):
    srv = S(("127.0.0.1", front + 20000), H)
    srv.ctx = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    srv.ctx.load_cert_chain(os.path.join(D, cert + ".pem"), os.path.join(D, cert + ".key"))
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    threading.Thread(target=relay, args=(front, front + 20000), daemon=True).start()
log(ev="up", tile_bytes={k: [len(b) for b in v] for k, v in TILES.items()}, bomb={k: len(v) for k, v in BOMB.items()})
print("serving", flush=True)
last = None
while True:
    time.sleep(1)
    now = dict(TOTAL)
    if now != last:
        log(ev="bytes", **now)
        last = now
