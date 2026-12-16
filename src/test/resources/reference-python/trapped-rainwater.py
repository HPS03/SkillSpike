import sys
d = sys.stdin.read().split(); h = list(map(int, d[1:1 + int(d[0])]))
l, r = 0, len(h) - 1; lm = rm = res = 0
while l < r:
    if h[l] < h[r]:
        lm = max(lm, h[l]); res += lm - h[l]; l += 1
    else:
        rm = max(rm, h[r]); res += rm - h[r]; r -= 1
print(res)
