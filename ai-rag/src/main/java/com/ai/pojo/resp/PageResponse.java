package com.ai.pojo.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 分页查询结果
 * @Version 1.0
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class PageResponse<T> {

    private long total; //总记录数
    private int page; //当前页码
    private int pageSize; //每页条数
    private List<T> data;

    public PageResponse(long total,List<T> data) {
        this.total = total;
        this.page = page;
        this.pageSize = pageSize;
        this.data = data;
    }
}
