package com.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.finance.entity.FinanceProduct;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FinanceProductMapper extends BaseMapper<FinanceProduct> {
}
