import java.io.*;
public class Main { public static void main(String[] a) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  String s = br.readLine().trim(), t = br.readLine().trim();
  if (s.length() != t.length()) { System.out.println(false); return; }
  int[] c = new int[26]; for (char ch : s.toCharArray()) c[ch - 'a']++; for (char ch : t.toCharArray()) c[ch - 'a']--;
  for (int v : c) if (v != 0) { System.out.println(false); return; }
  System.out.println(true);
}}
