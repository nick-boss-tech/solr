/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
import static jdk.internal.org.objectweb.asm.Opcodes.*;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.Set;
import jdk.internal.org.objectweb.asm.ClassReader;
import jdk.internal.org.objectweb.asm.ClassVisitor;
import jdk.internal.org.objectweb.asm.ClassWriter;
import jdk.internal.org.objectweb.asm.Label;
import jdk.internal.org.objectweb.asm.MethodVisitor;

/**
 * Gate-only startup probe for Jetty 12.1.14 on JDK 21. No agent classes are referenced from
 * Jetty. All observations belong to the individual session, with one serial client request.
 */
public final class AdmissionAgent implements ClassFileTransformer {
  private static final String SESSION = "org/eclipse/jetty/http2/HTTP2Session";
  private static final String STATE = SESSION + "$StreamsState";
  private static final String FLUSHER = "org/eclipse/jetty/http2/internal/HTTP2Flusher";
  private static final String END = "org/eclipse/jetty/io/EndPoint";
  private static final String HOOK = "Ljava/lang/Runnable;";
  private final boolean sham;
  private final boolean detail;
  private final boolean forced;

  public static void premain(String mode, Instrumentation instrumentation) {
    if (!Set.of("sham", "sample", "detail", "forced").contains(mode)) {
      throw new IllegalArgumentException(mode);
    }
    instrumentation.addTransformer(new AdmissionAgent(mode));
  }

  private AdmissionAgent(String mode) {
    sham = "sham".equals(mode);
    forced = "forced".equals(mode);
    detail = forced || "detail".equals(mode);
  }

  @Override
  public byte[] transform(
      ClassLoader loader, String name, Class<?> redefined, ProtectionDomain domain, byte[] bytes) {
    if (!SESSION.equals(name) && !STATE.equals(name) && !(detail && FLUSHER.equals(name))) {
      return null;
    }
    try {
      String location = domain.getCodeSource().getLocation().toString();
      if (!location.endsWith("jetty-http2-common-12.1.14.jar")) {
        throw new IllegalStateException("Unexpected Jetty origin " + location);
      }
      ClassReader reader = new ClassReader(bytes);
      ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
      Probe probe = new Probe(writer, name);
      reader.accept(probe, 0);
      probe.check();
      return writer.toByteArray();
    } catch (Throwable failure) {
      // Transformer exceptions normally leave the class unchanged. Make the test reject that run.
      System.setProperty("admission.agent.error", name + " " + failure);
      failure.printStackTrace(System.err);
      return null;
    }
  }

  private final class Probe extends ClassVisitor {
    final String owner;
    int samples, returns, shutdowns, writes, completions;

    Probe(ClassVisitor target, String owner) {
      super(ASM8, target);
      this.owner = owner;
    }

    @Override
    public void visitEnd() {
      if (SESSION.equals(owner)) {
        // The single sender stores input before the lock and publishes via the volatile ID on exit.
        visitField(ACC_PUBLIC, "probeInput", "Z", null, null).visitEnd();
        visitField(ACC_PUBLIC | ACC_VOLATILE, "probeId", "I", null, null).visitEnd();
        if (detail) {
          for (String n : new String[] {"Read", "Check", "Exit", "Write", "Written"}) {
            visitField(ACC_PUBLIC | ACC_VOLATILE, "probe" + n, "J", null, null).visitEnd();
          }
        }
        if (forced) {
          visitField(ACC_PUBLIC | ACC_VOLATILE, "probeBefore", HOOK, null, null).visitEnd();
          visitField(ACC_PUBLIC | ACC_VOLATILE, "probeAfter", HOOK, null, null).visitEnd();
        }
      }
      super.visitEnd();
    }

    void check() {
      if ((STATE.equals(owner) && (samples != 1 || returns < 1))
          || (SESSION.equals(owner) && detail && shutdowns != 1)
          || (FLUSHER.equals(owner) && (writes != 1 || completions != 1))) {
        throw new IllegalStateException("Missing or ambiguous hook in " + owner);
      }
    }

    @Override
    public MethodVisitor visitMethod(
        int access, String method, String desc, String signature, String[] errors) {
      MethodVisitor next = super.visitMethod(access, method, desc, signature, errors);
      boolean slot = STATE.equals(owner) && method.equals("reserveSlot") && desc.endsWith(")I");
      boolean shutdown =
          detail && SESSION.equals(owner) && method.equals("onShutdown") && desc.equals("()V");
      boolean flush = FLUSHER.equals(owner) && method.equals("process");
      boolean completed = FLUSHER.equals(owner) && method.equals("onSuccess") && desc.equals("()V");
      if (!slot && !shutdown && !flush && !completed) return next;

      return new MethodVisitor(ASM8, next) {
        // All inserted code restores the prior operand stack. Avoid frame computation and class
        // loading inside transformation. Forced hooks are the only added branches.
        private void session() {
          mv.visitVarInsn(ALOAD, 0);
          if (!shutdown) {
            mv.visitFieldInsn(GETFIELD, owner, slot ? "this$0" : "session", "L" + SESSION + ";");
          }
        }

        private void stamp(String field) {
          session();
          mv.visitMethodInsn(INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false);
          mv.visitFieldInsn(PUTFIELD, SESSION, "probe" + field, "J");
        }

        private void hook(String field) {
          Label skip = new Label();
          session();
          mv.visitFieldInsn(GETFIELD, SESSION, field, HOOK);
          mv.visitJumpInsn(IFNULL, skip);
          session();
          mv.visitFieldInsn(GETFIELD, SESSION, field, HOOK);
          mv.visitMethodInsn(INVOKEINTERFACE, "java/lang/Runnable", "run", "()V", true);
          mv.visitLabel(skip);
          mv.visitFrame(F_SAME, 0, null, 0, null);
        }

        @Override
        public void visitCode() {
          super.visitCode();
          if (shutdown) {
            shutdowns++;
            stamp("Read");
            if (forced) hook("probeBefore");
          }
          if (completed) {
            completions++;
            stamp("Written");
          }
        }

        @Override
        public void visitMethodInsn(int op, String target, String name, String type, boolean itf) {
          if (slot && name.equals("getMaxTotalLocalStreams") && type.equals("()I")) {
            // This receiver is the outer HTTP2Session, before taking StreamsState.lock. Sample
            // before adding any clock call. No selector-side code in the sham or sample arms.
            samples++;
            mv.visitInsn(DUP);
            if (sham) {
              mv.visitInsn(ICONST_0);
            } else {
              mv.visitInsn(DUP);
              mv.visitMethodInsn(INVOKEVIRTUAL, SESSION, "getEndPoint", "()L" + END + ";", false);
              mv.visitMethodInsn(INVOKEINTERFACE, END, "isInputShutdown", "()Z", true);
            }
            mv.visitFieldInsn(PUTFIELD, SESSION, "probeInput", "Z");
            if (detail) stamp("Check");
          }
          if (flush && target.equals(SESSION) && name.equals("getEndPoint")) {
            writes++;
            stamp("Write");
          }
          super.visitMethodInsn(op, target, name, type, itf);
        }

        @Override
        public void visitInsn(int opcode) {
          if (slot && opcode == IRETURN) {
            returns++;
            if (detail) stamp("Exit");
            mv.visitInsn(DUP);
            session();
            mv.visitInsn(SWAP);
            mv.visitFieldInsn(PUTFIELD, SESSION, "probeId", "I");
          }
          if (shutdown && forced && opcode == RETURN) hook("probeAfter");
          super.visitInsn(opcode);
        }
      };
    }
  }
}
