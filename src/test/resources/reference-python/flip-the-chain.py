import sys
d = sys.stdin.read().split(); n = int(d[0])
print(" ".join(reversed(d[1:1 + n])))
