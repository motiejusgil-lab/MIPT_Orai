package lt.mipt.weathermap;

public final class AppError extends Exception {
    public enum Kind { NETWORK, CREDENTIALS, EMAIL_EXISTS, RATE_LIMIT, DISABLED, CONFIG,
        SESSION, DATA, SERVER, STORAGE }
    public final Kind kind;
    public AppError(Kind kind) { super(kind.name()); this.kind = kind; }
    public AppError(Kind kind, Throwable cause) { super(kind.name(), cause); this.kind = kind; }
    public int messageResource() {
        switch (kind) {
            case CREDENTIALS: return R.string.error_credentials;
            case EMAIL_EXISTS: return R.string.error_email_exists;
            case RATE_LIMIT: return R.string.error_rate_limit;
            case DISABLED: return R.string.error_disabled;
            case CONFIG: return R.string.error_config;
            case SESSION: return R.string.error_session;
            case DATA: return R.string.error_data;
            case SERVER: return R.string.error_server;
            case STORAGE: return R.string.error_storage;
            default: return R.string.error_network;
        }
    }
}
