package com.agent.common.exception;

/**
 * 技能异常类
 */
public class SkillException extends RuntimeException{
    public SkillException(String msg){
        super(msg);
    }
}