package com.xichen.wiki.util;

/**
 * 用户名验证工具类
 * 统一管理用户名验证规则
 * 
 * @author xichen
 * @since 2024-12-07
 */
public class UsernameValidator {
    
    /**
     * 用户名格式正则表达式
     * 允许：字母、数字、下划线、中文
     */
    private static final String USERNAME_PATTERN = "^[a-zA-Z0-9_\\u4e00-\\u9fa5]+$";
    
    /**
     * 用户名最小长度
     */
    private static final int MIN_LENGTH = 3;
    
    /**
     * 用户名最大长度（注册时）
     */
    private static final int MAX_LENGTH = 20;
    
    /**
     * 用户名最大长度（登录时，防止恶意输入）
     */
    private static final int MAX_LENGTH_LOGIN = 50;
    
    /**
     * 验证用户名格式（用于注册和更新）
     * 
     * @param username 用户名
     * @return true 如果格式正确，false 否则
     */
    public static boolean isValidFormat(String username) {
        if (username == null || username.trim().isEmpty()) {
            return false;
        }
        return username.matches(USERNAME_PATTERN);
    }
    
    /**
     * 验证用户名长度（用于注册和更新）
     * 
     * @param username 用户名
     * @return true 如果长度在3-20之间，false 否则
     */
    public static boolean isValidLength(String username) {
        if (username == null) {
            return false;
        }
        int length = username.length();
        return length >= MIN_LENGTH && length <= MAX_LENGTH;
    }
    
    /**
     * 验证用户名长度（用于登录）
     * 
     * @param username 用户名
     * @return true 如果长度不超过50，false 否则
     */
    public static boolean isValidLengthForLogin(String username) {
        if (username == null) {
            return false;
        }
        return username.length() <= MAX_LENGTH_LOGIN;
    }
    
    /**
     * 完整验证用户名（用于注册和更新）
     * 
     * @param username 用户名
     * @return 验证结果消息，null表示验证通过
     */
    public static String validate(String username) {
        if (username == null || username.trim().isEmpty()) {
            return "用户名不能为空";
        }
        
        if (!isValidLength(username)) {
            return "用户名长度必须在3-20个字符之间";
        }
        
        if (!isValidFormat(username)) {
            return "用户名只能包含字母、数字、下划线和中文";
        }
        
        return null; // 验证通过
    }
    
    /**
     * 验证用户名（用于登录）
     * 
     * @param username 用户名
     * @return 验证结果消息，null表示验证通过
     */
    public static String validateForLogin(String username) {
        if (username == null || username.trim().isEmpty()) {
            return "用户名不能为空";
        }
        
        if (!isValidLengthForLogin(username)) {
            return "用户名长度不能超过50个字符";
        }
        
        if (!isValidFormat(username)) {
            return "用户名只能包含字母、数字、下划线和中文";
        }
        
        return null; // 验证通过
    }
    
    /**
     * 获取用户名格式说明
     * 
     * @return 格式说明字符串
     */
    public static String getFormatDescription() {
        return "用户名只能包含字母、数字、下划线和中文，长度3-20个字符";
    }
}

