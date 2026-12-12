package com.feinanshu.duiyucompiler.build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

public class Toolkit {

    private final File jars;
    private final File cache;

    public Toolkit(File jars, File cache) {
        this.jars = jars;
        this.cache = cache;
    }

    private ClassLoader loader(String zip) throws Exception {
        File opt = new File(cache, "opt");
        if (!opt.exists()) {
            opt.mkdirs();
        }
        final File resDir = new File(jars, "ecjres");
        final ClassLoader dex = new dalvik.system.DexClassLoader(new File(jars, zip).getAbsolutePath(),
                opt.getAbsolutePath(), null, Toolkit.class.getClassLoader());
        return new ClassLoader(dex) {
            public java.io.InputStream getResourceAsStream(String name) {
                java.io.File f = resFile(name);
                if (f != null && f.exists()) {
                    try {
                        return new java.io.FileInputStream(f);
                    } catch (Exception e) {
                        // fall through
                    }
                }
                return super.getResourceAsStream(name);
            }

            public java.net.URL getResource(String name) {
                java.io.File f = resFile(name);
                if (f != null && f.exists()) {
                    try {
                        return f.toURI().toURL();
                    } catch (Exception e) {
                        // fall through
                    }
                }
                return super.getResource(name);
            }

            private java.io.File resFile(String name) {
                if (name == null) {
                    return null;
                }
                String clean = name.startsWith("/") ? name.substring(1) : name;
                return new java.io.File(resDir, clean);
            }
        };
    }

    public String lastLog = "";


    static String trace(Throwable t) {
        if (t == null) return "null";
        StringBuilder sb = new StringBuilder();
        Throwable cur = t;
        int guard = 0;
        while (cur != null && guard++ < 4) {
            sb.append(cur).append('\n');
            cur = cur.getCause();
        }
        Throwable deep = t;
        guard = 0;
        while (deep.getCause() != null && guard++ < 4) deep = deep.getCause();
        int n = 0;
        for (StackTraceElement e : deep.getStackTrace()) {
            sb.append("  at ").append(e).append('\n');
            if (++n >= 8) break;
        }
        return sb.toString().trim();
    }

    public String probe() {
        try {
            ClassLoader cl = loader("ecj.zip");
            Class.forName("org.eclipse.jdt.internal.compiler.batch.Main", true, cl);
            return "ECJ初始化:ok";
        } catch (Throwable t) {
            return "ECJ初始化失败: " + trace(t);
        }
    }

    public boolean javac(File outDir, List<File> classpath, List<File> sources) {
        StringWriter log = new StringWriter();
        try {
            ClassLoader cl = loader("ecj.zip");
            Class<?> mainCls = cl.loadClass("org.eclipse.jdt.internal.compiler.batch.Main");
            Object main = mainCls.getConstructor(PrintWriter.class, PrintWriter.class, boolean.class)
                    .newInstance(new PrintWriter(log), new PrintWriter(log), Boolean.FALSE);
            Method compile = mainCls.getMethod("compile", String[].class);

            List<String> args = new ArrayList<String>();
            args.add("-source");
            args.add("8");
            args.add("-target");
            args.add("8");
            args.add("-nowarn");
            args.add("-proc:none");
            args.add("-encoding");
            args.add("UTF-8");
            args.add("-bootclasspath");
            args.add(classpath.get(0).getAbsolutePath());
            args.add("-cp");
            args.add(join(classpath));
            args.add("-d");
            args.add(outDir.getAbsolutePath());
            for (File f : sources) {
                args.add(f.getAbsolutePath());
            }

            Object r = compile.invoke(main, (Object) args.toArray(new String[0]));
            lastLog = log.toString();
            return r instanceof Boolean && ((Boolean) r).booleanValue();
        } catch (java.lang.reflect.InvocationTargetException t) {
            lastLog = "javac: " + trace(t.getCause());
            return false;
        } catch (Throwable t) {
            lastLog = "javac: " + trace(t);
            return false;
        }
    }

    public boolean dex(File outDir, File androidJar, List<File> inputs, int minApi) {
        try {
            ClassLoader cl = loader("d8.zip");
            Class<?> d8 = cl.loadClass("com.android.tools.r8.D8");
            Class<?> cmd = cl.loadClass("com.android.tools.r8.D8Command");
            Class<?> mode = cl.loadClass("com.android.tools.r8.OutputMode");

            Object builder = cmd.getMethod("builder").invoke(null);
            Class<?> bc = builder.getClass();

            Method addProgram = find(bc, "addProgramFiles");
            Method addLib = find(bc, "addLibraryFiles");
            Method setOut = find(bc, "setOutput");

            java.util.List<java.nio.file.Path> libs = new java.util.ArrayList<java.nio.file.Path>();
            libs.add(androidJar.toPath());
            addLib.invoke(builder, libs);
            java.util.List<java.nio.file.Path> progs = new java.util.ArrayList<java.nio.file.Path>();
            for (File f : inputs) {
                progs.add(f.toPath());
            }
            addProgram.invoke(builder, progs);

            Object dexMode = null;
            for (Object e : mode.getEnumConstants()) {
                if (e.toString().toLowerCase().contains("dexindexed")) {
                    dexMode = e;
                }
            }
            if (dexMode == null) {
                dexMode = mode.getEnumConstants()[0];
            }
            setOut.invoke(builder, outDir.toPath(), dexMode);

            Method minApiM = find(bc, "setMinApiLevel");
            minApiM.invoke(builder, Integer.valueOf(minApi));

            Object command = bc.getMethod("build").invoke(builder);
            Method run = d8.getMethod("run", cmd);
            run.invoke(null, command);
            return true;
        } catch (Throwable t) {
            lastLog = "dex: " + (t instanceof java.lang.reflect.InvocationTargetException ? t.getCause() : t);
            return false;
        }
    }

    private Method find(Class<?> c, String name) throws Exception {
        for (Method m : c.getMethods()) {
            if (m.getName().equals(name)) {
                return m;
            }
        }
        Class<?> x = c;
        while (x != null) {
            for (Method m : x.getDeclaredMethods()) {
                if (m.getName().equals(name)) {
                    return m;
                }
            }
            x = x.getSuperclass();
        }
        throw new NoSuchMethodException(name);
    }

    private String join(List<File> files) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < files.size(); i++) {
            if (i > 0) {
                sb.append(File.pathSeparatorChar);
            }
            sb.append(files.get(i).getAbsolutePath());
        }
        return sb.toString();
    }

    public static void copy(InputStream in, File out) throws Exception {
        FileOutputStream fo = new FileOutputStream(out);
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            fo.write(buf, 0, n);
        }
        fo.flush();
        fo.close();
        in.close();
    }
}