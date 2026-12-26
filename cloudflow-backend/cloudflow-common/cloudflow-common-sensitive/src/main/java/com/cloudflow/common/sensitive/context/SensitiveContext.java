package com.cloudflow.common.sensitive.context;

import java.util.function.Supplier;

/**
 * 请求级业务解敏上下文。
 * <p>
 * 默认关闭（所有角色统一脱敏）。仅允许经过权限校验与审计留痕的专用解敏接口显式开启，
 * 并在请求结束时由 {@link com.cloudflow.common.sensitive.config.SensitiveContextFilter} 强制清理，
 * 防止线程池复用导致上下文串号。
 */
public final class SensitiveContext {

    private static final ThreadLocal<Boolean> PLAINTEXT_ALLOWED = new ThreadLocal<>();

    private SensitiveContext() {
    }

    public static boolean isPlaintextAllowed() {
        return Boolean.TRUE.equals(PLAINTEXT_ALLOWED.get());
    }

    /**
     * 为当前 HTTP 请求的响应序列化开启业务字段明文输出（凭据类字段仍永久脱敏）。
     * 调用方必须先完成数据范围校验、角色/权限校验及审计日志记录。
     */
    public static void allowPlaintextForCurrentRequest() {
        PLAINTEXT_ALLOWED.set(Boolean.TRUE);
    }

    public static void clear() {
        PLAINTEXT_ALLOWED.remove();
    }

    public static Scope openPlaintextScope() {
        Boolean previous = PLAINTEXT_ALLOWED.get();
        PLAINTEXT_ALLOWED.set(Boolean.TRUE);
        return new Scope(previous);
    }

    public static <T> T runWithPlaintext(Supplier<T> supplier) {
        try (Scope ignored = openPlaintextScope()) {
            return supplier.get();
        }
    }

    public static final class Scope implements AutoCloseable {
        private final Boolean previous;
        private boolean closed;

        private Scope(Boolean previous) {
            this.previous = previous;
        }

        @Override
        public void close() {
            if (closed) {
                return;
            }
            closed = true;
            if (previous == null) {
                PLAINTEXT_ALLOWED.remove();
            } else {
                PLAINTEXT_ALLOWED.set(previous);
            }
        }
    }
}
