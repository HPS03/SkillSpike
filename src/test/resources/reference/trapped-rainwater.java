import java.util.*; import java.io.*;
public class Main { public static void main(String[] args) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  int n = Integer.parseInt(br.readLine().trim()); StringTokenizer st = new StringTokenizer(br.readLine());
  int[] h = new int[n]; for (int i = 0; i < n; i++) h[i] = Integer.parseInt(st.nextToken());
  int l = 0, r = n - 1; long lm = 0, rm = 0, res = 0;
  while (l < r) { if (h[l] < h[r]) { lm = Math.max(lm, h[l]); res += lm - h[l]; l++; } else { rm = Math.max(rm, h[r]); res += rm - h[r]; r--; } }
  System.out.println(res);
}}
