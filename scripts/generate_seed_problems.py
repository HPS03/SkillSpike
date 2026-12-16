#!/usr/bin/env python3
"""
Generates src/main/resources/seed/problems.json: original SkillSpike practice problems with
sample + hidden test cases. Expected outputs come from the reference solutions below.

Run:  python3 scripts/generate_seed_problems.py
The Java reference solutions in src/test/resources/reference/ are checked against these tests by
SeedProblemsJudgeTest, so both implementations must agree.
"""
import json
import os
import random
import sys

rng = random.Random(20261019)
problems = []


def starter(read_block, call_block, method):
    return (
        "import java.util.*;\nimport java.io.*;\n\npublic class Main {\n\n"
        + method
        + "\n    public static void main(String[] args) throws IOException {\n"
        + "        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));\n"
        + read_block
        + call_block
        + "    }\n}\n"
    )


READ_ARRAY = (
    "        int n = Integer.parseInt(br.readLine().trim());\n"
    "        int[] nums = new int[n];\n"
    "        StringTokenizer st = new StringTokenizer(n > 0 ? br.readLine() : \"\");\n"
    "        for (int i = 0; i < n; i++) nums[i] = Integer.parseInt(st.nextToken());\n"
)


def add(title, slug, difficulty, category, description, constraints, input_format, output_format,
        starter_code, cases, time_limit=2000):
    """cases: list of (input, expected, sample, explanation)"""
    tests = []
    for i, (inp, out, sample, expl) in enumerate(cases):
        tests.append({"input": inp, "expectedOutput": out, "sample": sample,
                      "explanation": expl, "orderIndex": i})
    problems.append({
        "title": title, "slug": slug, "description": description.strip(), "difficulty": difficulty,
        "category": category, "constraints": constraints.strip(), "inputFormat": input_format.strip(),
        "outputFormat": output_format.strip(), "starterCode": starter_code, "timeLimitMs": time_limit,
        "memoryLimitMb": 256, "testCases": tests,
    })


def arr_input(nums, *extra):
    lines = [str(len(nums)), " ".join(map(str, nums))]
    lines += [str(e) for e in extra]
    return "\n".join(lines) + "\n"


# ---------------------------------------------------------------- 1. Pair With Target Sum
def two_sum(nums, target):
    seen = {}
    for i, x in enumerate(nums):
        if target - x in seen:
            return seen[target - x], i
        seen[x] = i


def unique_pair_case(n, lo, hi):
    while True:
        nums = rng.sample(range(lo, hi), n)
        i, j = sorted(rng.sample(range(n), 2))
        target = nums[i] + nums[j]
        # make sure exactly one pair works
        cnt, seen = 0, set()
        for x in nums:
            if target - x in seen:
                cnt += 1
            seen.add(x)
        if cnt == 1:
            return nums, target


cases = [
    (arr_input([2, 7, 11, 15], 9), "0 1", True, "nums[0] + nums[1] = 2 + 7 = 9."),
    (arr_input([3, 2, 4], 6), "1 2", True, "nums[1] + nums[2] = 2 + 4 = 6."),
    (arr_input([3, 3], 6), "0 1", False, None),
    (arr_input([-1, -2, -3, -4, -5], -8), "2 4", False, None),
]
for n, lo, hi in [(10, -50, 50), (100, -1000, 1000), (1000, -10**6, 10**6), (20000, -10**9, 10**9)]:
    nums, t = unique_pair_case(n, lo, hi)
    a, b = two_sum(nums, t)
    cases.append((arr_input(nums, t), f"{a} {b}", False, None))
add("Pair With Target Sum", "pair-with-target-sum", "EASY", "Arrays",
    """
Given an array of integers `nums` and an integer `target`, find the two **different** positions
`i < j` such that `nums[i] + nums[j] == target`.

Every input has **exactly one** valid pair. Print the two indices (0-based) separated by a space.

Can you do better than checking every pair?
""",
    "2 <= n <= 10^5\n-10^9 <= nums[i], target <= 10^9\nExactly one valid answer exists.",
    "Line 1: n\nLine 2: n integers (nums)\nLine 3: target",
    "Two indices i and j (i < j) separated by a space.",
    starter(READ_ARRAY + "        int target = Integer.parseInt(br.readLine().trim());\n",
            "        int[] ans = pairWithTargetSum(nums, target);\n        System.out.println(ans[0] + \" \" + ans[1]);\n",
            "    static int[] pairWithTargetSum(int[] nums, int target) {\n        // TODO\n        return new int[]{0, 1};\n    }\n"),
    cases)


# ---------------------------------------------------------------- 2. Maximum Subarray Sum
def kadane(a):
    best = cur = a[0]
    for x in a[1:]:
        cur = max(x, cur + x)
        best = max(best, cur)
    return best


cases = [
    (arr_input([-2, 1, -3, 4, -1, 2, 1, -5, 4]), "6", True, "The subarray [4, -1, 2, 1] has the largest sum 6."),
    (arr_input([1]), "1", True, None),
    (arr_input([5, 4, -1, 7, 8]), "23", False, None),
    (arr_input([-3, -1, -2]), "-1", False, None),
]
for n in [10, 100, 5000, 20000]:
    a = [rng.randint(-10**4, 10**4) for _ in range(n)]
    cases.append((arr_input(a), str(kadane(a)), False, None))
a = [-rng.randint(1, 10**4) for _ in range(20000)]
cases.append((arr_input(a), str(kadane(a)), False, None))
add("Maximum Subarray Sum", "maximum-subarray-sum", "MEDIUM", "Arrays",
    """
Given an integer array `nums`, find the contiguous subarray (containing at least one number) with
the largest sum and print that sum.
""",
    "1 <= n <= 10^5\n-10^4 <= nums[i] <= 10^4",
    "Line 1: n\nLine 2: n integers",
    "A single integer: the maximum subarray sum.",
    starter(READ_ARRAY, "        System.out.println(maxSubarraySum(nums));\n",
            "    static long maxSubarraySum(int[] nums) {\n        // TODO\n        return 0;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 3. Best Day To Trade
def stock(p):
    lo, best = p[0], 0
    for x in p:
        lo = min(lo, x)
        best = max(best, x - lo)
    return best


cases = [
    (arr_input([7, 1, 5, 3, 6, 4]), "5", True, "Buy on day 1 (price 1) and sell on day 4 (price 6): profit 5."),
    (arr_input([7, 6, 4, 3, 1]), "0", True, "Prices only go down, so no profitable trade exists."),
    (arr_input([1]), "0", False, None),
    (arr_input([2, 4, 1]), "2", False, None),
]
for n in [10, 1000, 20000]:
    a = [rng.randint(0, 10**4) for _ in range(n)]
    cases.append((arr_input(a), str(stock(a)), False, None))
add("Best Day To Trade", "best-day-to-trade", "EASY", "Arrays",
    """
`prices[i]` is the price of a stock on day `i`. Choose one day to buy and a **later** day to sell
to maximise your profit. Print the maximum profit, or `0` if no profit is possible.
""",
    "1 <= n <= 10^5\n0 <= prices[i] <= 10^4",
    "Line 1: n\nLine 2: n integers (prices)",
    "A single integer: the maximum profit.",
    starter(READ_ARRAY, "        System.out.println(maxProfit(nums));\n",
            "    static int maxProfit(int[] prices) {\n        // TODO\n        return 0;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 4. Clean Palindrome
def clean_pal(s):
    t = [c.lower() for c in s if c.isalnum()]
    return "true" if t == t[::-1] else "false"


samples = ["A man, a plan, a canal: Panama", "race a car"]
hidden = [" ", "ab_a", "0P", "No 'x' in Nixon", "Was it a car or a cat I saw?", "abcdefg"]
long_half = "".join(rng.choice("abcXYZ019 ,.!") for _ in range(20000))
hidden.append(long_half + long_half[::-1])
hidden.append(long_half + "q" + long_half[::-1][1:] + "z")
cases = [(s + "\n", clean_pal(s), True, e) for s, e in zip(samples, [
    "After cleaning: \"amanaplanacanalpanama\", which reads the same backwards.",
    "After cleaning: \"raceacar\", which is not a palindrome."])]
cases += [(s + "\n", clean_pal(s), False, None) for s in hidden]
add("Clean Palindrome", "clean-palindrome", "EASY", "Strings",
    """
A phrase is a *clean palindrome* if, after converting all uppercase letters to lowercase and
removing every character that is not a letter or digit, it reads the same forwards and backwards.

Given a string `s`, print `true` if it is a clean palindrome, otherwise `false`.
""",
    "1 <= |s| <= 10^5\ns consists of printable ASCII characters.",
    "One line: the string s (it may contain spaces).",
    "true or false",
    starter("        String s = br.readLine();\n        if (s == null) s = \"\";\n",
            "        System.out.println(isCleanPalindrome(s));\n",
            "    static boolean isCleanPalindrome(String s) {\n        // TODO\n        return false;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 5. Same Letters
def anagram(a, b):
    return "true" if sorted(a) == sorted(b) else "false"


pairs = [("anagram", "nagaram", True, "Both words use exactly the same letters."),
         ("rat", "car", True, "'t' and 'c' differ.")]
hid = [("a", "a"), ("ab", "a"), ("aacc", "ccac"), ("listen", "silent")]
w = "".join(rng.choice("abcdefghijklmnopqrstuvwxyz") for _ in range(50000))
lw = list(w); rng.shuffle(lw)
hid.append((w, "".join(lw)))
lw2 = lw[:]; lw2[0] = "a" if lw2[0] != "a" else "b"
hid.append((w, "".join(lw2)))
cases = [(f"{a}\n{b}\n", anagram(a, b), True, e) for a, b, _, e in pairs]
cases += [(f"{a}\n{b}\n", anagram(a, b), False, None) for a, b in hid]
add("Same Letters", "same-letters", "EASY", "Strings",
    """
Given two lowercase strings `s` and `t`, print `true` if `t` can be formed by rearranging all the
letters of `s` (each letter used exactly as many times), otherwise print `false`.
""",
    "1 <= |s|, |t| <= 5 * 10^4\ns and t contain only lowercase English letters.",
    "Line 1: s\nLine 2: t",
    "true or false",
    starter("        String s = br.readLine().trim();\n        String t = br.readLine().trim();\n",
            "        System.out.println(sameLetters(s, t));\n",
            "    static boolean sameLetters(String s, String t) {\n        // TODO\n        return false;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 6. Flip The Chain
def ll_case(vals):
    return arr_input(vals) if vals else "0\n\n", " ".join(map(str, vals[::-1]))


cases = []
for vals, sample, expl in [([1, 2, 3, 4, 5], True, "The chain 1→2→3→4→5 becomes 5→4→3→2→1."),
                           ([1, 2], True, None), ([7], False, None), ([], False, None)]:
    inp, out = ll_case(vals)
    cases.append((inp, out, sample, expl))
for n in [100, 5000]:
    inp, out = ll_case([rng.randint(-5000, 5000) for _ in range(n)])
    cases.append((inp, out, False, None))
add("Flip The Chain", "flip-the-chain", "EASY", "Linked Lists",
    """
You are given the values of a singly linked list from head to tail. Reverse the list and print its
values from the new head to the new tail, separated by spaces.

Try to build the list with your own `Node` class and reverse it **in place** by re-pointing the
`next` references, instead of just printing the array backwards.

If the list is empty, print an empty line.
""",
    "0 <= n <= 5000\n-5000 <= value <= 5000",
    "Line 1: n (number of nodes)\nLine 2: n integers (node values, head first; empty when n = 0)",
    "The reversed list's values separated by spaces.",
    """import java.util.*;
import java.io.*;

public class Main {

    static class Node {
        int val;
        Node next;
        Node(int val) { this.val = val; }
    }

    static Node reverse(Node head) {
        // TODO: reverse the list in place
        return head;
    }

    public static void main(String[] args) throws IOException {
        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(br.readLine().trim());
        String line = br.readLine();
        StringTokenizer st = new StringTokenizer(line == null ? "" : line);
        Node dummy = new Node(0), tail = dummy;
        for (int i = 0; i < n; i++) { tail.next = new Node(Integer.parseInt(st.nextToken())); tail = tail.next; }

        StringBuilder sb = new StringBuilder();
        for (Node cur = reverse(dummy.next); cur != null; cur = cur.next) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(cur.val);
        }
        System.out.println(sb);
    }
}
""",
    cases)


# ---------------------------------------------------------------- 7. Balanced Brackets
def balanced(s):
    st = []
    pairs = {")": "(", "]": "[", "}": "{"}
    for c in s:
        if c in "([{":
            st.append(c)
        elif not st or st.pop() != pairs[c]:
            return "false"
    return "true" if not st else "false"


def gen_balanced(n):
    out, st = [], []
    for _ in range(n):
        if st and (rng.random() < 0.5 or len(st) > n - len(out) - len(st)):
            out.append({"(": ")", "[": "]", "{": "}"}[st.pop()])
        else:
            c = rng.choice("([{")
            st.append(c)
            out.append(c)
    while st:
        out.append({"(": ")", "[": "]", "{": "}"}[st.pop()])
    return "".join(out)


samp = [("()[]{}", "Every bracket is closed by the same type, in the right order."),
        ("(]", "'(' is closed by ']'."),
        ("([{}])", None)]
cases = [(s + "\n", balanced(s), True, e) for s, e in samp]
hid = ["(", ")", "([)]", "{[]}", "((((((((((", gen_balanced(10000), gen_balanced(50000)]
b = gen_balanced(50000)
hid.append(b[:-1] + ("(" if b[-1] != "(" else ")"))
cases += [(s + "\n", balanced(s), False, None) for s in hid]
add("Balanced Brackets", "balanced-brackets", "EASY", "Stack & Queue",
    """
Given a string containing only the characters `(`, `)`, `[`, `]`, `{` and `}`, decide whether it is
**balanced**:

1. Every opening bracket is closed by a bracket of the same type.
2. Brackets are closed in the correct order.

Print `true` or `false`.
""",
    "1 <= |s| <= 10^5",
    "One line: the string s",
    "true or false",
    starter("        String s = br.readLine().trim();\n", "        System.out.println(isBalanced(s));\n",
            "    static boolean isBalanced(String s) {\n        // TODO\n        return false;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 8. Tree In-Order Walk
def inorder_from_level(tokens):
    if not tokens or tokens[0] == "null":
        return ""
    nodes = [None if t == "null" else [int(t), None, None] for t in tokens]
    root = nodes[0]
    q, i = [root], 1
    qi = 0
    while qi < len(q) and i < len(nodes):
        cur = q[qi]; qi += 1
        if i < len(nodes):
            cur[1] = nodes[i]
            if nodes[i] is not None: q.append(nodes[i])
            i += 1
        if i < len(nodes):
            cur[2] = nodes[i]
            if nodes[i] is not None: q.append(nodes[i])
            i += 1
    res, st, cur = [], [], root
    while st or cur:
        while cur:
            st.append(cur); cur = cur[1]
        cur = st.pop(); res.append(cur[0]); cur = cur[2]
    return " ".join(map(str, res))


def random_tree_tokens(n):
    # build random shape via level order
    tokens = [str(rng.randint(-100, 100))]
    pending = 1
    created = 1
    while pending > 0:
        pending -= 1
        for _ in range(2):
            if created < n and rng.random() < 0.7:
                tokens.append(str(rng.randint(-100, 100))); created += 1; pending += 1
            else:
                tokens.append("null")
    while tokens and tokens[-1] == "null":
        tokens.pop()
    return tokens


def tree_case(tokens):
    return f"{len(tokens)}\n{' '.join(tokens)}\n", inorder_from_level(tokens)


cases = []
for toks, sample, expl in [("1 null 2 3".split(), True, "Visit left subtree, node, then right subtree: 1, 3, 2."),
                           ("4 2 6 1 3 5 7".split(), True, None), (["1"], False, None)]:
    i, o = tree_case(toks); cases.append((i, o, sample, expl))
cases.append(("0\n\n", "", False, None))
for n in [20, 500, 3000]:
    i, o = tree_case(random_tree_tokens(n)); cases.append((i, o, False, None))
# a deep left-leaning chain
toks = ["1"]
for v in range(2, 1001):
    toks += [str(v), "null"]
while toks[-1] == "null": toks.pop()
i, o = tree_case(toks); cases.append((i, o, False, None))
add("Tree In-Order Walk", "tree-in-order-walk", "EASY", "Trees",
    """
A binary tree is given in **level order**: values are listed level by level from left to right, and
`null` marks a missing child (children of `null` are not listed). For example `1 null 2 3` is:

```
1
 \\
  2
 /
3
```

Print the values in **in-order** (left subtree, node, right subtree), separated by spaces. Print an
empty line for an empty tree.
""",
    "0 <= number of nodes <= 3000\n-100 <= value <= 100",
    "Line 1: k, the number of tokens\nLine 2: k tokens (integers or null)",
    "The in-order traversal, space separated.",
    """import java.util.*;
import java.io.*;

public class Main {

    static class TreeNode {
        int val;
        TreeNode left, right;
        TreeNode(int val) { this.val = val; }
    }

    static List<Integer> inorder(TreeNode root) {
        // TODO
        return new ArrayList<>();
    }

    public static void main(String[] args) throws IOException {
        BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
        int k = Integer.parseInt(br.readLine().trim());
        String line = br.readLine();
        String[] t = (line == null || k == 0) ? new String[0] : line.trim().split("\\\\s+");
        TreeNode root = null;
        if (k > 0 && !t[0].equals("null")) {
            root = new TreeNode(Integer.parseInt(t[0]));
            ArrayDeque<TreeNode> q = new ArrayDeque<>();
            q.add(root);
            int i = 1;
            while (!q.isEmpty() && i < t.length) {
                TreeNode cur = q.poll();
                if (i < t.length && !t[i].equals("null")) { cur.left = new TreeNode(Integer.parseInt(t[i])); q.add(cur.left); }
                i++;
                if (i < t.length && !t[i].equals("null")) { cur.right = new TreeNode(Integer.parseInt(t[i])); q.add(cur.right); }
                i++;
            }
        }
        StringBuilder sb = new StringBuilder();
        for (int v : inorder(root)) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(v);
        }
        System.out.println(sb);
    }
}
""",
    cases)


# ---------------------------------------------------------------- 9. Count The Islands
def islands(grid):
    r, c = len(grid), len(grid[0])
    seen = [[False] * c for _ in range(r)]
    cnt = 0
    for i in range(r):
        for j in range(c):
            if grid[i][j] == "1" and not seen[i][j]:
                cnt += 1
                st = [(i, j)]; seen[i][j] = True
                while st:
                    x, y = st.pop()
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        a, b2 = x + dx, y + dy
                        if 0 <= a < r and 0 <= b2 < c and grid[a][b2] == "1" and not seen[a][b2]:
                            seen[a][b2] = True; st.append((a, b2))
    return cnt


def grid_case(grid):
    return f"{len(grid)} {len(grid[0])}\n" + "\n".join(grid) + "\n", str(islands(grid))


g1 = ["11110", "11010", "11000", "00000"]
g2 = ["11000", "11000", "00100", "00011"]
cases = [grid_case(g1) + (True, "All the land is connected, so there is 1 island."),
         grid_case(g2) + (True, "Three separate groups of land.")]
cases.append(grid_case(["0"]) + (False, None))
cases.append(grid_case(["1"]) + (False, None))
cases.append(grid_case(["10101", "01010", "10101"]) + (False, None))
for r, c, p in [(30, 30, 0.45), (200, 200, 0.5), (300, 300, 0.6)]:
    g = ["".join("1" if rng.random() < p else "0" for _ in range(c)) for _ in range(r)]
    cases.append(grid_case(g) + (False, None))
# one huge snake island (deep DFS)
g = []
for i in range(300):
    if i % 2 == 0:
        g.append("1" * 300)
    else:
        g.append(("0" * 299 + "1") if i % 4 == 1 else ("1" + "0" * 299))
cases.append(grid_case(g) + (False, None))
add("Count The Islands", "count-the-islands", "MEDIUM", "Graphs",
    """
You are given an `r x c` map where `1` is land and `0` is water. An **island** is a group of land
cells connected horizontally or vertically (not diagonally). Count the islands.
""",
    "1 <= r, c <= 300",
    "Line 1: r c\nNext r lines: a string of c characters, each 0 or 1",
    "A single integer: the number of islands.",
    starter("        StringTokenizer st = new StringTokenizer(br.readLine());\n"
            "        int r = Integer.parseInt(st.nextToken()), c = Integer.parseInt(st.nextToken());\n"
            "        char[][] grid = new char[r][];\n"
            "        for (int i = 0; i < r; i++) grid[i] = br.readLine().trim().toCharArray();\n",
            "        System.out.println(countIslands(grid));\n",
            "    static int countIslands(char[][] grid) {\n        // TODO\n        return 0;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 10. Staircase Ways
def stairs(n):
    a, b = 1, 1
    for _ in range(n):
        a, b = b, a + b
    return a


cases = [("2\n", "2", True, "1+1 or 2."), ("3\n", "3", True, "1+1+1, 1+2 or 2+1.")]
cases += [(f"{n}\n", str(stairs(n)), False, None) for n in [1, 5, 10, 20, 35, 45, 70, 90]]
add("Staircase Ways", "staircase-ways", "EASY", "Dynamic Programming",
    """
You are climbing a staircase with `n` steps. Each move you climb either **1** or **2** steps. In how
many distinct ways can you reach the top?

The answer can be large, so use a 64-bit integer (`long`).
""",
    "1 <= n <= 90",
    "One integer n",
    "The number of distinct ways.",
    starter("        int n = Integer.parseInt(br.readLine().trim());\n", "        System.out.println(ways(n));\n",
            "    static long ways(int n) {\n        // TODO\n        return 0;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 11. Fewest Coins
def coin_change(coins, amount):
    INF = float("inf")
    dp = [0] + [INF] * amount
    for a in range(1, amount + 1):
        for c in coins:
            if c <= a and dp[a - c] + 1 < dp[a]:
                dp[a] = dp[a - c] + 1
    return dp[amount] if dp[amount] != INF else -1


def coin_case(coins, amount):
    return arr_input(coins, amount), str(coin_change(coins, amount))


cases = [coin_case([1, 2, 5], 11) + (True, "11 = 5 + 5 + 1, which uses 3 coins."),
         coin_case([2], 3) + (True, "3 cannot be made from coins of value 2."),
         coin_case([1], 0) + (True, None)]
for coins, amount in [([1], 1), ([186, 419, 83, 408], 6249), ([2, 5, 10, 1], 27), ([3, 7], 5),
                      ([1, 7, 10], 14)]:
    cases.append(coin_case(coins, amount) + (False, None))
for _ in range(3):
    coins = rng.sample(range(1, 500), 12)
    cases.append(coin_case(coins, 10000) + (False, None))
add("Fewest Coins", "fewest-coins", "MEDIUM", "Dynamic Programming",
    """
You have an unlimited supply of coins of each value in `coins`. Print the **fewest** number of coins
needed to make exactly `amount`, or `-1` if it is impossible.
""",
    "1 <= n <= 12\n1 <= coins[i] <= 2^31 - 1\n0 <= amount <= 10^4",
    "Line 1: n\nLine 2: n integers (coin values)\nLine 3: amount",
    "A single integer: the fewest coins, or -1.",
    starter(READ_ARRAY + "        int amount = Integer.parseInt(br.readLine().trim());\n",
            "        System.out.println(fewestCoins(nums, amount));\n",
            "    static int fewestCoins(int[] coins, int amount) {\n        // TODO\n        return -1;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 12. Longest Unique Stretch
def longest_unique(s):
    last, start, best = {}, 0, 0
    for i, ch in enumerate(s):
        if ch in last and last[ch] >= start:
            start = last[ch] + 1
        last[ch] = i
        best = max(best, i - start + 1)
    return best


samp = [("abcabcbb", "\"abc\" is the longest stretch without a repeated character."),
        ("bbbbb", "\"b\""), ("pwwkew", "\"wke\" — note \"pwke\" is not contiguous.")]
cases = [(s + "\n", str(longest_unique(s)), True, e) for s, e in samp]
hid = ["a", "au", "dvdf", "abba", "tmmzuxt"]
hid.append("".join(rng.choice("abcdefghijklmnopqrstuvwxyz0123456789") for _ in range(50000)))
hid.append("".join(rng.choice("ab") for _ in range(50000)))
alpha = "".join(chr(c) for c in range(33, 127))
hid.append((alpha * 600)[:50000])
cases += [(s + "\n", str(longest_unique(s)), False, None) for s in hid]
add("Longest Unique Stretch", "longest-unique-stretch", "MEDIUM", "Strings",
    """
Given a string `s`, find the length of the longest **contiguous** substring that contains no
repeated character.
""",
    "1 <= |s| <= 5 * 10^4\ns consists of printable ASCII characters without spaces.",
    "One line: the string s",
    "A single integer: the length of the longest such substring.",
    starter("        String s = br.readLine().trim();\n", "        System.out.println(longestUnique(s));\n",
            "    static int longestUnique(String s) {\n        // TODO\n        return 0;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 13. Find In Sorted Array
def bs_case(nums, target):
    try:
        idx = nums.index(target)
    except ValueError:
        idx = -1
    return arr_input(nums, target), str(idx)


cases = [bs_case([-1, 0, 3, 5, 9, 12], 9) + (True, "9 is at index 4."),
         bs_case([-1, 0, 3, 5, 9, 12], 2) + (True, "2 is not in the array.")]
cases.append(bs_case([5], 5) + (False, None))
cases.append(bs_case([5], -5) + (False, None))
for n in [1000, 20000]:
    nums = sorted(rng.sample(range(-10**6, 10**6), n))
    cases.append(bs_case(nums, rng.choice(nums)) + (False, None))
    cases.append(bs_case(nums, nums[0]) + (False, None))
    cases.append(bs_case(nums, nums[-1] + 1) + (False, None))
add("Find In Sorted Array", "find-in-sorted-array", "EASY", "Searching",
    """
Given a sorted array of **distinct** integers `nums` and a `target`, print the index of `target`, or
`-1` if it is not present. Aim for `O(log n)` time.
""",
    "1 <= n <= 10^5\n-10^6 <= nums[i], target <= 10^6\nnums is sorted in increasing order.",
    "Line 1: n\nLine 2: n integers\nLine 3: target",
    "The index of target, or -1.",
    starter(READ_ARRAY + "        int target = Integer.parseInt(br.readLine().trim());\n",
            "        System.out.println(search(nums, target));\n",
            "    static int search(int[] nums, int target) {\n        // TODO\n        return -1;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 14. Merge Overlapping Ranges
def merge(iv):
    iv = sorted(iv)
    out = []
    for a, b2 in iv:
        if out and a <= out[-1][1]:
            out[-1][1] = max(out[-1][1], b2)
        else:
            out.append([a, b2])
    return out


def merge_case(iv):
    inp = f"{len(iv)}\n" + "\n".join(f"{a} {b2}" for a, b2 in iv) + "\n"
    return inp, "\n".join(f"{a} {b2}" for a, b2 in merge(iv))


cases = [merge_case([(1, 3), (2, 6), (8, 10), (15, 18)]) + (True, "[1,3] and [2,6] overlap and become [1,6]."),
         merge_case([(1, 4), (4, 5)]) + (True, "Ranges that touch are merged too.")]
for iv in [[(1, 4)], [(1, 4), (0, 4)], [(1, 4), (2, 3)], [(5, 6), (1, 2), (3, 4)]]:
    cases.append(merge_case(iv) + (False, None))
for n in [100, 3000, 10000]:
    iv = []
    for _ in range(n):
        a = rng.randint(0, 10**6); iv.append((a, a + rng.randint(0, 50)))
    cases.append(merge_case(iv) + (False, None))
add("Merge Overlapping Ranges", "merge-overlapping-ranges", "MEDIUM", "Sorting",
    """
You are given `n` closed ranges `[start, end]`. Merge every group of overlapping (or touching)
ranges and print the result sorted by start, one range per line.
""",
    "1 <= n <= 3 * 10^4\n0 <= start <= end <= 10^6 + 50",
    "Line 1: n\nNext n lines: start end",
    "The merged ranges, one per line as: start end",
    starter("        int n = Integer.parseInt(br.readLine().trim());\n"
            "        int[][] ranges = new int[n][2];\n"
            "        for (int i = 0; i < n; i++) {\n"
            "            StringTokenizer st = new StringTokenizer(br.readLine());\n"
            "            ranges[i][0] = Integer.parseInt(st.nextToken());\n"
            "            ranges[i][1] = Integer.parseInt(st.nextToken());\n"
            "        }\n",
            "        StringBuilder sb = new StringBuilder();\n"
            "        for (int[] r : merge(ranges)) sb.append(r[0]).append(' ').append(r[1]).append('\\n');\n"
            "        System.out.print(sb);\n",
            "    static List<int[]> merge(int[][] ranges) {\n        // TODO\n        return new ArrayList<>();\n    }\n"),
    cases)


# ---------------------------------------------------------------- 15. Trapped Rainwater
def trap(h):
    l, r = 0, len(h) - 1
    lm = rm = res = 0
    while l < r:
        if h[l] < h[r]:
            lm = max(lm, h[l]); res += lm - h[l]; l += 1
        else:
            rm = max(rm, h[r]); res += rm - h[r]; r -= 1
    return res


cases = [(arr_input([0, 1, 0, 2, 1, 0, 1, 3, 2, 1, 2, 1]), "6", True, "6 units of water are trapped between the bars."),
         (arr_input([4, 2, 0, 3, 2, 5]), "9", True, None)]
for h in [[1], [2, 0, 2], [5, 4, 3, 2, 1], [1, 2, 3, 4, 5], [3, 0, 0, 0, 3]]:
    cases.append((arr_input(h), str(trap(h)), False, None))
for n in [1000, 20000]:
    h = [rng.randint(0, 10**5) for _ in range(n)]
    cases.append((arr_input(h), str(trap(h)), False, None))
add("Trapped Rainwater", "trapped-rainwater", "HARD", "Two Pointers",
    """
`n` bars of width 1 stand side by side; `height[i]` is the height of bar `i`. After heavy rain,
how many units of water are trapped between the bars?

The answer may not fit in a 32-bit integer.
""",
    "1 <= n <= 10^5\n0 <= height[i] <= 10^5",
    "Line 1: n\nLine 2: n integers (heights)",
    "A single integer: the total trapped water.",
    starter(READ_ARRAY, "        System.out.println(trappedWater(nums));\n",
            "    static long trappedWater(int[] height) {\n        // TODO\n        return 0;\n    }\n"),
    cases)


# ---------------------------------------------------------------- 16. Edit Steps
def edit(a, b2):
    n, m = len(a), len(b2)
    prev = list(range(m + 1))
    for i in range(1, n + 1):
        cur = [i] + [0] * m
        for j in range(1, m + 1):
            cur[j] = prev[j - 1] if a[i - 1] == b2[j - 1] else 1 + min(prev[j - 1], prev[j], cur[j - 1])
        prev = cur
    return prev[m]


def rnd_word(n, alpha="abcde"):
    return "".join(rng.choice(alpha) for _ in range(n))


samp = [("horse", "ros", "horse → rorse (replace h) → rose (delete r) → ros (delete e)."),
        ("intention", "execution", None)]
cases = [(f"{a}\n{b2}\n", str(edit(a, b2)), True, e) for a, b2, e in samp]
hid = [("a", "a"), ("a", "b"), ("abc", "abc"), ("kitten", "sitting"), ("abcdef", "azced")]
hid += [(rnd_word(300), rnd_word(280)), (rnd_word(1500), rnd_word(1500)), (rnd_word(2000, "ab"), rnd_word(2000, "ab"))]
cases += [(f"{a}\n{b2}\n", str(edit(a, b2)), False, None) for a, b2 in hid]
add("Edit Steps", "edit-steps", "HARD", "Dynamic Programming",
    """
Given two words `a` and `b`, print the minimum number of single-character operations needed to turn
`a` into `b`. Allowed operations: **insert** a character, **delete** a character, **replace** a
character.
""",
    "1 <= |a|, |b| <= 2000\nBoth words contain lowercase English letters.",
    "Line 1: a\nLine 2: b",
    "A single integer: the minimum number of operations.",
    starter("        String a = br.readLine().trim();\n        String b = br.readLine().trim();\n",
            "        System.out.println(editSteps(a, b));\n",
            "    static int editSteps(String a, String b) {\n        // TODO\n        return 0;\n    }\n"),
    cases, time_limit=3000)


# ---------------------------------------------------------------- write
root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
out = os.path.join(root, "src", "main", "resources", "seed", "problems.json")
with open(out, "w") as f:
    json.dump(problems, f, separators=(",", ":"))
print(f"Wrote {len(problems)} problems, {sum(len(p['testCases']) for p in problems)} tests, "
      f"{os.path.getsize(out) // 1024} KB -> {out}", file=sys.stderr)
