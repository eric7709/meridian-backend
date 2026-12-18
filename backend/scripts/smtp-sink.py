"""Minimal SMTP sink: proves the reset mail is really handed to a mail server.

Accepts one message per connection, answers the few commands JavaMail sends, writes the raw
message to /tmp/captured-mail.txt, then quits. Nothing here is part of the app.
"""
import socket

CAPTURE = "/tmp/captured-mail.txt"
srv = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
srv.bind(("127.0.0.1", 2525))
srv.listen(1)
print("smtp sink listening on 2525", flush=True)

conn, _ = srv.accept()
conn.settimeout(10)
f = conn.makefile("rwb", buffering=0)


def say(line):
    f.write((line + "\r\n").encode())


say("220 sink.local ESMTP")
data_mode = False
body = []
while True:
    try:
        raw = f.readline()
    except socket.timeout:
        break
    if not raw:
        break
    line = raw.decode(errors="replace").rstrip("\r\n")
    if data_mode:
        if line == ".":
            data_mode = False
            open(CAPTURE, "w").write("\n".join(body))
            say("250 OK queued")
        else:
            body.append(line)
        continue
    upper = line.upper()
    if upper.startswith("EHLO"):
        say("250-sink.local")
        say("250 SIZE 10485760")
    elif upper.startswith("HELO"):
        say("250 sink.local")
    elif upper.startswith("MAIL FROM") or upper.startswith("RCPT TO"):
        say("250 OK")
    elif upper.startswith("DATA"):
        data_mode = True
        say("354 End data with <CR><LF>.<CR><LF>")
    elif upper.startswith("QUIT"):
        say("221 Bye")
        break
    else:
        say("250 OK")
conn.close()
srv.close()
print("captured %d lines -> %s" % (len(body), CAPTURE), flush=True)
