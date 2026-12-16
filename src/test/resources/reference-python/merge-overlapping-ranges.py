import sys
d = sys.stdin.read().split(); n = int(d[0])
r = sorted((int(d[1 + 2 * i]), int(d[2 + 2 * i])) for i in range(n)); out = []
for a, b in r:
    if out and a <= out[-1][1]: out[-1][1] = max(out[-1][1], b)
    else: out.append([a, b])
sys.stdout.write("\n".join(f"{a} {b}" for a, b in out) + "\n")
