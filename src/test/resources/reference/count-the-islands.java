import java.util.*; import java.io.*;
public class Main { public static void main(String[] a) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  StringTokenizer st = new StringTokenizer(br.readLine()); int r = Integer.parseInt(st.nextToken()), c = Integer.parseInt(st.nextToken());
  char[][] g = new char[r][]; for (int i = 0; i < r; i++) g[i] = br.readLine().trim().toCharArray();
  int cnt = 0; int[] dx = {1,-1,0,0}, dy = {0,0,1,-1}; ArrayDeque<int[]> s = new ArrayDeque<>();
  for (int i = 0; i < r; i++) for (int j = 0; j < c; j++) if (g[i][j] == '1') {
    cnt++; g[i][j] = '0'; s.push(new int[]{i, j});
    while (!s.isEmpty()) { int[] p = s.pop(); for (int d = 0; d < 4; d++) { int x = p[0] + dx[d], y = p[1] + dy[d];
      if (x >= 0 && y >= 0 && x < r && y < c && g[x][y] == '1') { g[x][y] = '0'; s.push(new int[]{x, y}); } } }
  }
  System.out.println(cnt);
}}
