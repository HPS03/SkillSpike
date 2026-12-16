import java.util.*; import java.io.*;
public class Main { public static void main(String[] a) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  int n = Integer.parseInt(br.readLine().trim()); StringTokenizer st = new StringTokenizer(br.readLine());
  int[] x = new int[n]; for (int i = 0; i < n; i++) x[i] = Integer.parseInt(st.nextToken());
  long t = Long.parseLong(br.readLine().trim()); HashMap<Long,Integer> seen = new HashMap<>();
  for (int i = 0; i < n; i++) { Integer j = seen.get(t - x[i]); if (j != null) { System.out.println(j + " " + i); return; } seen.put((long) x[i], i); }
}}
