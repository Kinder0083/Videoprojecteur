import java.lang.reflect.*;
import java.util.*;
import java.io.*;

/** hyks : pilotage du trapeze HY350 Max (com.softwinner.tv.AwTvDisplayManager).
 *  Modes : methods | class | set ... | daemon <fifo> <ack>  (service resident). */
public class HyKs {
    static final String CLS = "com.softwinner.tv.AwTvDisplayManager";

    static String sig(Method m) {
        StringBuilder b = new StringBuilder();
        b.append(Modifier.isStatic(m.getModifiers()) ? "static " : "").append(m.getReturnType().getName()).append(' ').append(m.getName()).append('(');
        Class<?>[] p = m.getParameterTypes();
        for (int i = 0; i < p.length; i++) { if (i > 0) b.append(", "); b.append(p[i].getName()); }
        return b.append(')').toString();
    }

    static void apply(Object mgr, Method m, float zh, float zv, int[] v) throws Throwable {
        // ordre attendu par la fonction : lbx, lby, rbx, rby, ltx, lty, rtx, rty
        m.invoke(mgr, zh, zv, v[4], v[5], v[6], v[7], v[0], v[1], v[2], v[3]);
    }

    static void writeAck(String ack, String s) {
        if (ack == null) return;
        try (FileWriter w = new FileWriter(ack)) { w.write(s + "\n"); } catch (Throwable t) {}
    }

    public static void main(String[] a) throws Throwable {
        String cmd = a.length > 0 ? a[0] : "methods";
        Class<?> c = Class.forName(CLS);
        if (cmd.equals("methods")) {
            String f = a.length > 1 ? a[1].toLowerCase() : "";
            for (Constructor<?> k : c.getDeclaredConstructors()) System.out.println("CTOR " + k);
            for (Field fl : c.getDeclaredFields()) if (Modifier.isStatic(fl.getModifiers())) System.out.println("FIELD " + fl.getType().getName() + " " + fl.getName());
            List<String> out = new ArrayList<>();
            for (Method m : c.getDeclaredMethods()) { String s = sig(m); if (f.isEmpty() || s.toLowerCase().contains(f)) out.add(s); }
            Collections.sort(out);
            for (String s : out) System.out.println(s);
            return;
        }
        if (cmd.equals("class")) {
            Class<?> k = Class.forName(a[1]);
            for (Field fl : k.getDeclaredFields()) System.out.println("FIELD " + fl.getType().getName() + " " + fl.getName());
            for (Method m : k.getDeclaredMethods()) System.out.println(sig(m));
            for (Constructor<?> ct : k.getDeclaredConstructors()) System.out.println("CTOR " + ct);
            return;
        }
        if (cmd.equals("set")) {
            if (a.length != 11) { System.out.println("ERR usage: set zH zV ltx lty rtx rty lbx lby rbx rby"); System.exit(2); }
            float zh = Float.parseFloat(a[1]), zv = Float.parseFloat(a[2]);
            int[] v = new int[8];
            for (int i = 0; i < 8; i++) { v[i] = Integer.parseInt(a[3 + i]); if (v[i] < 0) v[i] = 0; int mx = (i % 2 == 0) ? 900 : 500; if (v[i] > mx) v[i] = mx; }
            Object mgr = c.getMethod("getInstance").invoke(null);
            Method m = c.getMethod("setKeystoreValue", float.class, float.class, int.class, int.class, int.class, int.class, int.class, int.class, int.class, int.class);
            apply(mgr, m, zh, zv, v);
            System.out.println("OK set ltx=" + v[0] + " lty=" + v[1] + " rtx=" + v[2] + " rty=" + v[3] + " lbx=" + v[4] + " lby=" + v[5] + " rbx=" + v[6] + " rby=" + v[7]);
            return;
        }
        if (cmd.equals("daemon")) {
            // daemon <fifo> [ackfile] : lit des lignes "zH zV ltx lty rtx rty lbx lby rbx rby" et les applique.
            String fifo = a[1];
            String ack = a.length > 2 ? a[2] : null;
            try (FileWriter w = new FileWriter("/proc/self/oom_score_adj")) { w.write("-900"); } catch (Throwable t) {}
            Object mgr = c.getMethod("getInstance").invoke(null);
            Method m = c.getMethod("setKeystoreValue", float.class, float.class, int.class, int.class, int.class, int.class, int.class, int.class, int.class, int.class);
            // O_RDWR sur un fifo : ouverture non bloquante, jamais d'EOF (pas de busy-loop, pas d'ecriture perdue)
            RandomAccessFile raf = new RandomAccessFile(fifo, "rw");
            writeAck(ack, "READY " + System.currentTimeMillis());
            String line;
            while ((line = raf.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;
                if (line.equals("quit")) break;
                String[] t = line.split("\\s+");
                if (t.length != 10) { writeAck(ack, "ERR args " + t.length); continue; }
                try {
                    float zh = Float.parseFloat(t[0]), zv = Float.parseFloat(t[1]);
                    int[] v = new int[8];
                    for (int i = 0; i < 8; i++) { v[i] = Integer.parseInt(t[2 + i]); if (v[i] < 0) v[i] = 0; int mx = (i % 2 == 0) ? 900 : 500; if (v[i] > mx) v[i] = mx; }
                    apply(mgr, m, zh, zv, v);
                    writeAck(ack, "OK " + System.currentTimeMillis());
                } catch (Throwable e) { writeAck(ack, "ERR " + e); }
            }
            raf.close();
            return;
        }
        System.out.println("usage: methods [filtre] | class <nom> | set zH zV ltx lty rtx rty lbx lby rbx rby | daemon <fifo> [ack]");
    }
}
