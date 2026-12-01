package com.eighteenChen.framework.common.response;

import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class Result<T> {
    private Integer code;
    private String msg;
    private T data;

    public Result(Integer code, String msg, T data) {
        this.code = code;
        this.msg = msg;
        this.data = data;
    }

    public static<T> Result<T> success(){
        return new Result<>(Constants.CODE_200,null,null);
    }
    public static<T> Result<T> success(T data){
        return new Result<>(Constants.CODE_200,null,data);
    }
    public static<T> Result<T> success(String msg){
        return new Result<>(Constants.CODE_200,msg,null);
    }
    public static<T> Result<T> success(Integer code,T data){
        return new Result<>(code,null,data);
    }


    public static<T> Result<T> error(){
        return new Result<>(Constants.CODE_500,"系统错误",null);
    }
    public static<T> Result<T> error(Integer code){
        return new Result<>(code,null,null);
    }
    public static<T> Result<T> error(String msg){
        return new Result<>(Constants.CODE_500,msg,null);
    }

    public static<T> Result<T> error(Integer code,String msg){
        return new Result<>(code,msg,null);
    }

    public static<T> Result<T> error(Integer code, String msg, T data){
        return new Result<>(code,msg,data);
    }
}
