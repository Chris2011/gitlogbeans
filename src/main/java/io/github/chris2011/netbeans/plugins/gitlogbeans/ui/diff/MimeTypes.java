package io.github.chris2011.netbeans.plugins.gitlogbeans.ui.diff;

/**
 * Maps file extensions to MIME types for the NetBeans diff tool.
 */
final class MimeTypes {

    private MimeTypes() {}

    static String forPath(String path) {
        int dot = path.lastIndexOf('.');
        if (dot < 0) return "text/plain";
        switch (path.substring(dot + 1).toLowerCase()) {
            case "java":       return "text/x-java";
            case "xml":        return "text/xml";
            case "html":
            case "htm":        return "text/html";
            case "js":         return "text/javascript";
            case "ts":         return "application/typescript";
            case "css":        return "text/css";
            case "json":       return "application/json";
            case "md":         return "text/x-markdown";
            case "py":         return "text/x-python";
            case "sh":
            case "bash":       return "application/x-sh";
            case "yml":
            case "yaml":       return "text/x-yaml";
            case "properties": return "text/x-properties";
            case "sql":        return "text/x-sql";
            case "kt":         return "text/x-kotlin";
            case "groovy":
            case "gradle":     return "text/x-groovy";
            case "c":
            case "h":          return "text/x-csrc";
            case "cpp":
            case "hpp":        return "text/x-c++src";
            default:           return "text/plain";
        }
    }
}
