package com.bili.watch;

import java.util.Locale;

/** 简单四则运算解析：+ - * / % 与括号，够计算器用。 */
final class Calc {
    private Calc() {}

    private static String src;
    private static int pos;

    static double eval(String s) {
        src = s == null ? "" : s.replace(" ", "");
        pos = 0;
        double v = expr();
        if (pos < src.length()) throw new IllegalArgumentException("bad");
        if (Double.isNaN(v) || Double.isInfinite(v)) throw new IllegalArgumentException("bad");
        return v;
    }

    private static double expr() {
        double v = term();
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '+') { pos++; v += term(); }
            else if (c == '-') { pos++; v -= term(); }
            else break;
        }
        return v;
    }

    private static double term() {
        double v = factor();
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '*') { pos++; v *= factor(); }
            else if (c == '/') {
                pos++;
                double d = factor();
                if (d == 0) throw new IllegalArgumentException("div0");
                v /= d;
            } else break;
        }
        return v;
    }

    private static double factor() {
        double v = unary();
        while (pos < src.length() && src.charAt(pos) == '%') {
            pos++;
            v = v / 100d;
        }
        return v;
    }

    private static double unary() {
        if (pos < src.length() && src.charAt(pos) == '-') { pos++; return -unary(); }
        if (pos < src.length() && src.charAt(pos) == '+') { pos++; return unary(); }
        return atom();
    }

    private static double atom() {
        if (pos >= src.length()) throw new IllegalArgumentException("end");
        char c = src.charAt(pos);
        if (c == '(') {
            pos++;
            double v = expr();
            if (pos >= src.length() || src.charAt(pos) != ')') throw new IllegalArgumentException(")");
            pos++;
            return v;
        }
        int start = pos;
        while (pos < src.length()) {
            char d = src.charAt(pos);
            if ((d >= '0' && d <= '9') || d == '.') pos++;
            else break;
        }
        if (start == pos) throw new IllegalArgumentException("num");
        return Double.parseDouble(src.substring(start, pos));
    }

    static String fmt(double v) {
        if (Math.abs(v) < 1e15 && Math.abs(v - Math.rint(v)) < 1e-9) {
            return String.valueOf((long) Math.rint(v));
        }
        String t = String.format(Locale.US, "%.6f", v);
        while (t.endsWith("0")) t = t.substring(0, t.length() - 1);
        if (t.endsWith(".")) t = t.substring(0, t.length() - 1);
        return t;
    }
}
