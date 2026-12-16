import java.util.*; import java.io.*;
public class Main { public static void main(String[] args) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  int n = Integer.parseInt(br.readLine().trim()); int[][] r = new int[n][2];
  for (int i = 0; i < n; i++) { StringTokenizer st = new StringTokenizer(br.readLine()); r[i][0] = Integer.parseInt(st.nextToken()); r[i][1] = Integer.parseInt(st.nextToken()); }
  Arrays.sort(r, (p, q) -> p[0] != q[0] ? Integer.compare(p[0], q[0]) : Integer.compare(p[1], q[1]));
  StringBuilder sb = new StringBuilder(); int s = r[0][0], e = r[0][1];
  for (int i = 1; i < n; i++) { if (r[i][0] <= e) e = Math.max(e, r[i][1]); else { sb.append(s).append(' ').append(e).append('\n'); s = r[i][0]; e = r[i][1]; } }
  sb.append(s).append(' ').append(e).append('\n'); System.out.print(sb);
}}
