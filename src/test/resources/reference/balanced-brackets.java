import java.util.*; import java.io.*;
public class Main { public static void main(String[] a) throws IOException {
  String s = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
  ArrayDeque<Character> st = new ArrayDeque<>();
  for (char c : s.toCharArray()) {
    if (c == '(' || c == '[' || c == '{') st.push(c);
    else { if (st.isEmpty()) { System.out.println(false); return; } char o = st.pop();
      if ((c == ')' && o != '(') || (c == ']' && o != '[') || (c == '}' && o != '{')) { System.out.println(false); return; } }
  }
  System.out.println(st.isEmpty());
}}
