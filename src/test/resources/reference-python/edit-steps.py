a = input().strip(); b = input().strip(); m = len(b)
prev = list(range(m + 1))
for i in range(1, len(a) + 1):
    cur = [i] + [0] * m; ai = a[i - 1]
    for j in range(1, m + 1):
        if ai == b[j - 1]: cur[j] = prev[j - 1]
        else:
            x = prev[j - 1]; y = prev[j]; z = cur[j - 1]
            cur[j] = 1 + (x if x < y and x < z else (y if y < z else z))
    prev = cur
print(prev[m])
