package cn.z201.example.transaction.dao;

import cn.z201.example.transaction.entity.TradeOrder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TradeOrderDao extends BaseMapper<TradeOrder> {
}
