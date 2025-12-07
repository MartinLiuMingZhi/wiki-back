package com.xichen.wiki.util;

/**
 * 密码验证工具类
 * 统一管理密码验证规则
 * 
 * @author xichen
 * @since 2024-12-07
 */
public class PasswordValidator {
    
    /**
     * 密码最小长度
     */
    private static final int MIN_LENGTH = 8;
    
    /**
     * 密码最大长度
     */
    private static final int MAX_LENGTH = 20;
    
    /**
     * 验证密码是否符合要求
     * 要求：长度8-20字符，必须包含字母、数字和特殊字符
     * 
     * @param password 密码
     * @return 验证结果消息，null表示验证通过
     */
    public static String validate(String password) {
        if (password == null || password.trim().isEmpty()) {
            return "密码不能为空";
        }
        
        // 检查长度
        if (password.length() < MIN_LENGTH) {
            return String.format("密码长度至少需要%d个字符", MIN_LENGTH);
        }
        
        if (password.length() > MAX_LENGTH) {
            return String.format("密码长度不能超过%d个字符", MAX_LENGTH);
        }
        
        // 检查是否包含字母
        if (!hasLetter(password)) {
            return "密码必须包含至少一个字母";
        }
        
        // 检查是否包含数字
        if (!hasDigit(password)) {
            return "密码必须包含至少一个数字";
        }
        
        // 检查是否包含特殊字符
        if (!hasSpecialChar(password)) {
            return "密码必须包含至少一个特殊字符（如：!@#$%^&*等）";
        }
        
        return null; // 验证通过
    }
    
    /**
     * 检查是否包含字母（大小写均可）
     */
    private static boolean hasLetter(String password) {
        return password != null && password.matches(".*[a-zA-Z].*");
    }
    
    /**
     * 检查是否包含数字
     */
    private static boolean hasDigit(String password) {
        return password != null && password.matches(".*\\d.*");
    }
    
    /**
     * 检查是否包含特殊字符
     */
    private static boolean hasSpecialChar(String password) {
        return password != null && password.matches(".*[@$!%*?&#^()_+\\-=\\[\\]{};':\"\\\\|,.<>\\/].*");
    }
    
    /**
     * 获取密码要求说明
     * 
     * @return 说明字符串
     */
    public static String getRequirementDescription() {
        return String.format(
            "密码要求：长度%d-%d个字符，必须包含字母、数字和特殊字符",
            MIN_LENGTH, MAX_LENGTH
        );
    }
}

