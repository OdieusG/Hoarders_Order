import socket, struct
class Rcon:
    def __init__(self, host, port, password):
        self.s = socket.create_connection((host, port), timeout=30); self.id = 0
        self._send(3, password); self._recv()
    def _send(self, kind, body):
        self.id += 1
        data = struct.pack('<ii', self.id, kind) + body.encode() + b'\x00\x00'
        self.s.sendall(struct.pack('<i', len(data)) + data)
    def _recv(self):
        n = struct.unpack('<i', self._read(4))[0]; d = self._read(n)
        return d[8:-2].decode('utf-8', 'replace')
    def _read(self, n):
        b = b''
        while len(b) < n:
            c = self.s.recv(n - len(b))
            if not c: raise EOFError
            b += c
        return b
    def cmd(self, c):
        self._send(2, c); return self._recv()
