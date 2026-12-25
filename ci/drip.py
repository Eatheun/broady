import socket, threading, time
s = socket.socket(); s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1); s.bind(("0.0.0.0", 8099)); s.listen(8)
def serve(c):
    try:
        path = c.recv(4096).split()[1]
        if path == b"/good": c.sendall(b"HTTP/1.1 200 OK\r\nContent-Length: 4\r\n\r\nabcd"); return
        c.sendall(b"HTTP/1.1 200 OK\r\nContent-Length: 100\r\n\r\n" if path == b"/body" else b"HTTP/1.1 200 OK\r\nX-Slow: ")
        for _ in range(60): c.sendall(b"x"); time.sleep(3)
    except OSError: pass
    finally: c.close()
while True: threading.Thread(target=serve, args=(s.accept()[0],), daemon=True).start()
