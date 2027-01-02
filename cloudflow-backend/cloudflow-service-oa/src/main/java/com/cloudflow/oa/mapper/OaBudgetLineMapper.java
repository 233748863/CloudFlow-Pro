package com.cloudflow.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cloudflow.oa.domain.OaBudgetLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface OaBudgetLineMapper extends BaseMapper<OaBudgetLine> {

    List<OaBudgetLine> selectByBudgetId(@Param("budgetId") Long budgetId);

    OaBudgetLine selectByBudgetIdAndSubjectCode(@Param("budgetId") Long budgetId,
                                                @Param("subjectCode") String subjectCode);

    int deleteByBudgetId(@Param("budgetId") Long budgetId);

    int reserveAmount(@Param("lineId") Long lineId, @Param("amount") BigDecimal amount);

    int releaseAmount(@Param("lineId") Long lineId, @Param("amount") BigDecimal amount);

    int writeoffAmount(@Param("lineId") Long lineId, @Param("amount") BigDecimal amount);

    int forceWriteoffAmount(@Param("lineId") Long lineId, @Param("amount") BigDecimal amount);

    int adjustAmount(@Param("lineId") Long lineId, @Param("amount") BigDecimal amount);
}
