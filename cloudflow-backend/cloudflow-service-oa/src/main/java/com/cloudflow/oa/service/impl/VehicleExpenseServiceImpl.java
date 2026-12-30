package com.cloudflow.oa.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.oa.domain.VehicleExpense;
import com.cloudflow.oa.domain.vo.VehicleExpenseStatsVO;
import com.cloudflow.oa.domain.vo.VehicleExpenseVO;
import com.cloudflow.oa.mapper.VehicleExpenseMapper;
import com.cloudflow.oa.service.IVehicleExpenseService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class VehicleExpenseServiceImpl extends ServiceImpl<VehicleExpenseMapper, VehicleExpense>
        implements IVehicleExpenseService {

    @Override
    public PageResult<VehicleExpenseVO> queryPage(VehicleExpense expense, PageQuery pageQuery, String startDate, String endDate) {
        Page<VehicleExpenseVO> page = (Page<VehicleExpenseVO>) baseMapper.selectExpensePage(pageQuery.build(), expense, startDate, endDate);
        return PageResult.build(page);
    }

    @Override
    public VehicleExpenseStatsVO getExpenseStats(String startDate, String endDate) {
        VehicleExpenseStatsVO vo = new VehicleExpenseStatsVO();
        Map<String, Object> summary = baseMapper.selectExpenseStats(startDate, endDate);
        if (summary != null) {
            vo.setTotalAmount(toBigDecimal(summary.get("totalAmount")));
            vo.setCount(toLong(summary.get("count")));
            vo.setMonthlyAmount(toBigDecimal(summary.get("monthlyAmount")));
            vo.setLastMonthAmount(toBigDecimal(summary.get("lastMonthAmount")));
        }
        Map<String, BigDecimal> byType = new LinkedHashMap<>();
        List<Map<String, Object>> grouped = baseMapper.selectExpenseGroupByType(startDate, endDate);
        if (grouped != null) {
            for (Map<String, Object> item : grouped) {
                Object type = item.get("expenseType");
                if (type != null) {
                    byType.put(String.valueOf(type), toBigDecimal(item.get("amount")));
                }
            }
        }
        vo.setByType(byType);
        return vo;
    }

    @Override
    public List<VehicleExpenseVO> listRecentByVehicleId(Long vehicleId, Integer limit) {
        return baseMapper.selectRecentExpensesByVehicleId(vehicleId, limit == null || limit <= 0 ? 10 : limit);
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        return new BigDecimal(String.valueOf(value));
    }

    private Long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(String.valueOf(value));
    }
}
