package shared;

public class VersionInfo {
    private final String branch;
    private final String frontendJava;
    private final String backendJava;

    public VersionInfo(String branch, String frontendJava, String backendJava) {
        this.branch = branch;
        this.frontendJava = frontendJava;
        this.backendJava = backendJava;
    }

    public String getBranch() {
        return branch;
    }

    public String getFrontendJava() {
        return frontendJava;
    }

    public String getBackendJava() {
        return backendJava;
    }

    public boolean isValidPair() {
        if (frontendJava == null || backendJava == null) {
            return false;
        }
        return !frontendJava.equals(backendJava);
    }
}
