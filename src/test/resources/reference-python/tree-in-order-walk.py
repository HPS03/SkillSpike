import sys
from collections import deque
d = sys.stdin.read().split(); k = int(d[0]); t = d[1:1 + k]
if not t or t[0] == "null":
    print(); sys.exit()
val = {0: int(t[0])}; left = {}; right = {}; q = deque([0]); i = 1
while q and i < len(t):
    c = q.popleft()
    if i < len(t) and t[i] != "null": val[i] = int(t[i]); left[c] = i; q.append(i)
    i += 1
    if i < len(t) and t[i] != "null": val[i] = int(t[i]); right[c] = i; q.append(i)
    i += 1
out = []; st = []; cur = 0
while st or cur is not None:
    while cur is not None: st.append(cur); cur = left.get(cur)
    cur = st.pop(); out.append(val[cur]); cur = right.get(cur)
print(" ".join(map(str, out)))
