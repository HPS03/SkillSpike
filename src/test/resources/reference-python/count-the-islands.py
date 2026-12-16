import sys
d = sys.stdin.read().split(); r, c = int(d[0]), int(d[1]); g = [list(row) for row in d[2:2 + r]]
cnt = 0
for i in range(r):
    for j in range(c):
        if g[i][j] == '1':
            cnt += 1; g[i][j] = '0'; st = [(i, j)]
            while st:
                x, y = st.pop()
                for a, b in ((x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)):
                    if 0 <= a < r and 0 <= b < c and g[a][b] == '1':
                        g[a][b] = '0'; st.append((a, b))
print(cnt)
