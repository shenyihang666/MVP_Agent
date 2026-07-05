"""
SSE Streaming Timing Test — raw socket version for precise byte-level timing.
Run: python sse_timing_test.py
"""
import socket
import time
import json

HOST = "127.0.0.1"
PORT = 8080
BODY = json.dumps({"sessionId": "", "message": "1+1等于几？用计算器工具"})
REQUEST = (
    f"POST /api/agent/chat HTTP/1.1\r\n"
    f"Host: {HOST}:{PORT}\r\n"
    f"Content-Type: application/json\r\n"
    f"Content-Length: {len(BODY.encode('utf-8'))}\r\n"
    f"Connection: close\r\n"
    f"\r\n"
    f"{BODY}"
).encode("utf-8")

print("=" * 60)
print("SSE Streaming Timing Test (raw socket)")
print("=" * 60)

sock = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
sock.settimeout(120)
sock.connect((HOST, PORT))
sock.sendall(REQUEST)

# Read response byte by byte
last_event_time = time.time()
events = []
buffer = b""
current_event = ""
body_started = False

while True:
    try:
        chunk = sock.recv(1)
    except socket.timeout:
        break
    if not chunk:
        break

    buffer += chunk

    # Detect end of headers
    if not body_started and b"\r\n\r\n" in buffer:
        header_end = buffer.index(b"\r\n\r\n") + 4
        headers = buffer[:header_end].decode("utf-8", errors="replace")
        body_started = True
        buffer = buffer[header_end:]

        # Parse key headers
        for line in headers.split("\r\n"):
            if line.lower().startswith("content-type:"):
                print(f"Content-Type: {line.split(':', 1)[1].strip()}")
            if line.lower().startswith("transfer-encoding:"):
                print(f"Transfer-Encoding: {line.split(':', 1)[1].strip()}")
        print("-" * 60)
        last_event_time = time.time()

    # Parse SSE lines from buffer
    while b"\n" in buffer:
        nl = buffer.index(b"\n")
        line_bytes = buffer[:nl]
        buffer = buffer[nl + 1:]
        line = line_bytes.decode("utf-8", errors="replace").strip()

        if not line:
            continue

        if line.startswith("event:"):
            current_event = line[6:].strip()
        elif line.startswith("data:"):
            now = time.time()
            elapsed_ms = (now - last_event_time) * 1000
            last_event_time = now

            data_str = line[5:].strip()
            try:
                data = json.loads(data_str)
            except:
                data = {"raw": data_str[:60]}

            phase = data.get("phase", "")
            content = data.get("content", "")
            content_display = str(content)[:40] + "..." if len(str(content)) > 40 else str(content)

            events.append({"type": current_event, "phase": phase, "elapsed_ms": elapsed_ms})

            marker = ""
            if current_event == "status":
                marker = f"[{phase}] {data.get('message', '')}"
            elif current_event == "text":
                if content_display:
                    marker = f"'{content_display}'"
                else:
                    marker = "(empty)"
            elif current_event == "tool_call":
                marker = f"{data.get('name', '')}({str(data.get('arguments', ''))[:40]})"
            elif current_event == "tool_result":
                marker = f"ok={data.get('success')}"
            elif current_event == "done":
                marker = f"steps={data.get('totalSteps')} tokens={data.get('totalTokens')}"
            elif current_event == "error":
                marker = str(data.get('message', ''))[:80]

            print(f"[+{elapsed_ms:8.1f}ms] {current_event:12s} {marker}")

sock.close()

print("-" * 60)
print(f"\nTotal events: {len(events)}")

status_phases = [e["phase"] for e in events if e["type"] == "status" and e["phase"]]
text_events = [e for e in events if e["type"] == "text"]

print(f"Status phases: {status_phases}")
print(f"Text chunks: {len(text_events)}")

if len(text_events) >= 2:
    intervals = [e["elapsed_ms"] for e in text_events[:15]]
    total = sum(i for i in intervals if i > 0)
    nonzero = [i for i in intervals if i > 0]
    print(f"Text chunk intervals (first 15, ms): {intervals}")
    if nonzero:
        print(f"Non-zero intervals: {len(nonzero)}, avg: {sum(nonzero)/len(nonzero):.1f}ms")

    long_intervals = [i for i in intervals if i > 50]
    if long_intervals:
        print(f"✅ VERDICT: Streaming confirmed — {len(long_intervals)} intervals > 50ms")
    elif total > 500:
        print(f"✅ VERDICT: Streaming confirmed — text spans {total:.0f}ms total")
    else:
        print(f"⚠️  VERDICT: Possible buffering — total text time only {total:.0f}ms")

if "thinking" in status_phases:
    print("✅ Phase 'thinking' present")
if "responding" in status_phases:
    print("✅ Phase 'responding' present")
