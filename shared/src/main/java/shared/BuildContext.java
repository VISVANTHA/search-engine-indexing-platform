package shared;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BuildContext {
    private static final Pattern BRANCH_PATTERN =
            Pattern.compile("^Java_FE(\\d+)_BE(\\d+)$");

    private final String branch;
    private final int frontendJava;
    private final int backendJava;

    public BuildContext(String branch, int frontendJava, int backendJava) {
        this.branch = branch;
        this.frontendJava = frontendJava;
        this.backendJava = backendJava;
    }

    public static BuildContext fromBranch(String branchName) {
        if (branchName == null) {
            throw new IllegalArgumentException("Branch name is required");
        }
        Matcher matcher = BRANCH_PATTERN.matcher(branchName.trim());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid branch: " + branchName);
        }
        int frontend = Integer.parseInt(matcher.group(1));
        int backend = Integer.parseInt(matcher.group(2));
        if (frontend == backend) {
            throw new IllegalArgumentException("Same-version branches are forbidden: " + branchName);
        }
        return new BuildContext(branchName.trim(), frontend, backend);
    }

    public String getBranch() {
        return branch;
    }

    public int getFrontendJava() {
        return frontendJava;
    }

    public int getBackendJava() {
        return backendJava;
    }

    public int getSharedJava() {
        return Math.min(frontendJava, backendJava);
    }

    public VersionInfo toVersionInfo() {
        return new VersionInfo(branch, String.valueOf(frontendJava), String.valueOf(backendJava));
    }
}
