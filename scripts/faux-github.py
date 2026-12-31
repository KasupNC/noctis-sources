#!/usr/bin/env python3
"""Imite le dépôt noctis-test pour essayer une mise à jour complète : python3 scripts/faux-github.py DOSSIER [PORT]

DOSSIER contient version.json et l'APK. L'accès accepté est « github_pat_essai_essai ».
Fabriquer l'application avec -Pnoctis.updateHost=http://10.0.2.2:8099 (l'ordinateur, vu d'un émulateur).
"""
import http.server, os, sys

class Handler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        path = self.path.split("?")[0]
        file = os.path.join(sys.argv[1], os.path.basename(path))
        code = 401 if self.headers.get("Authorization") != "Bearer github_pat_essai_essai" else 200 if path.startswith("/repos/KasupNC/noctis-test/contents/") and os.path.isfile(file) else 404
        body = open(file, "rb").read() if code == 200 else b""
        self.send_response(code)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("GitHub-Authentication-Token-Expiration", "2027-12-31 03:59:32 UTC")
        self.end_headers()
        self.wfile.write(body)

http.server.ThreadingHTTPServer(("127.0.0.1", int(sys.argv[2]) if len(sys.argv) > 2 else 8099), Handler).serve_forever()
