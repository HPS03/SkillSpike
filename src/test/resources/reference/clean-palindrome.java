import java.io.*;
public class Main { public static void main(String[] a) throws IOException {
  BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
  String s = br.readLine(); if (s == null) s = "";
  int i = 0, j = s.length() - 1; boolean ok = true;
  while (i < j) {
    char x = s.charAt(i), y = s.charAt(j);
    if (!Character.isLetterOrDigit(x)) { i++; continue; }
    if (!Character.isLetterOrDigit(y)) { j--; continue; }
    if (Character.toLowerCase(x) != Character.toLowerCase(y)) { ok = false; break; }
    i++; j--;
  }
  System.out.println(ok);
}}
