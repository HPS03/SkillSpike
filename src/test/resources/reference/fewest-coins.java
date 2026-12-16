import java.util.*; import java.io.*;
public class Main { public static void main(String[] args) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  int n = Integer.parseInt(br.readLine().trim()); StringTokenizer st = new StringTokenizer(br.readLine());
  int[] c = new int[n]; for (int i = 0; i < n; i++) c[i] = Integer.parseInt(st.nextToken());
  int amt = Integer.parseInt(br.readLine().trim()); int[] dp = new int[amt + 1]; Arrays.fill(dp, Integer.MAX_VALUE); dp[0] = 0;
  for (int x = 1; x <= amt; x++) for (int v : c) if (v <= x && dp[x - v] != Integer.MAX_VALUE) dp[x] = Math.min(dp[x], dp[x - v] + 1);
  System.out.println(dp[amt] == Integer.MAX_VALUE ? -1 : dp[amt]);
}}
