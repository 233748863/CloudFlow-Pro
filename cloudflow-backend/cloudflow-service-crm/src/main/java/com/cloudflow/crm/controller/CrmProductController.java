package com.cloudflow.crm.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.crm.domain.CrmPriceBook;
import com.cloudflow.crm.domain.CrmProduct;
import com.cloudflow.crm.domain.dto.CrmPriceBookEntryDTO;
import com.cloudflow.crm.domain.dto.CrmPriceBookQueryDTO;
import com.cloudflow.crm.domain.dto.CrmPriceBookSaveDTO;
import com.cloudflow.crm.domain.dto.CrmProductQueryDTO;
import com.cloudflow.crm.domain.dto.CrmProductSaveDTO;
import com.cloudflow.crm.domain.vo.CrmPriceBookEntryVO;
import com.cloudflow.crm.domain.vo.CrmPriceBookVO;
import com.cloudflow.crm.domain.vo.CrmProductVO;
import com.cloudflow.crm.service.ICrmPriceBookService;
import com.cloudflow.crm.service.ICrmProductService;
import com.cloudflow.crm.service.impl.CrmPriceBookEntryService;
import com.cloudflow.crm.support.CrmControllerConverter;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * CRM 产品目录、价目表与价目表明细控制器（合并原 CrmPriceBookController）。
 */
@RestController
@SaCheckLogin
@RequiredArgsConstructor
public class CrmProductController {

    private final ICrmProductService crmProductService;
    private final ICrmPriceBookService crmPriceBookService;
    private final CrmPriceBookEntryService priceBookEntryService;

    @GetMapping("/product/list")
    @SaCheckPermission("crm:product:list")
    public R<PageResult<CrmProductVO>> list(CrmProductQueryDTO query, PageQuery pageQuery) {
        return R.ok(CrmControllerConverter.mapPage(
                crmProductService.queryPage(CrmControllerConverter.toProductQueryEntity(query), pageQuery),
                CrmControllerConverter::toProductVO));
    }

    @GetMapping("/product/{id}")
    @SaCheckPermission("crm:product:list")
    public R<CrmProductVO> getInfo(@PathVariable("id") Long id) {
        CrmProduct product = crmProductService.getById(id);
        return product == null || !Integer.valueOf(0).equals(product.getDeleted())
                ? R.fail("产品不存在")
                : R.ok(CrmControllerConverter.toProductVO(product));
    }

    @SysLog("新增CRM产品")
    @RepeatSubmit
    @PostMapping("/product")
    @SaCheckPermission("crm:product:add")
    public R<Void> add(@RequestBody CrmProductSaveDTO product) {
        try {
            return R.result(crmProductService.createProduct(CrmControllerConverter.toProductEntity(product)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改CRM产品")
    @PutMapping("/product")
    @SaCheckPermission("crm:product:edit")
    public R<Void> edit(@RequestBody CrmProductSaveDTO product) {
        try {
            return R.result(crmProductService.updateProduct(CrmControllerConverter.toProductEntity(product)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除CRM产品")
    @DeleteMapping("/product/{ids}")
    @SaCheckPermission("crm:product:remove")
    public R<Void> remove(@PathVariable("ids") List<Long> ids) {
        List<CrmProduct> updates = new ArrayList<>();
        for (Long id : ids) {
            CrmProduct product = new CrmProduct();
            product.setProductId(id);
            product.setDeleted(1);
            updates.add(product);
        }
        crmProductService.updateBatchById(updates);
        return R.ok();
    }

    @GetMapping("/price-book/list")
    @SaCheckPermission("crm:price-book:list")
    public R<PageResult<CrmPriceBookVO>> listPriceBooks(CrmPriceBookQueryDTO query, PageQuery pageQuery) {
        return R.ok(CrmControllerConverter.mapPage(
                crmPriceBookService.queryPage(CrmControllerConverter.toPriceBookQueryEntity(query), pageQuery),
                CrmControllerConverter::toPriceBookVO));
    }

    @GetMapping("/price-book/{id}")
    @SaCheckPermission("crm:price-book:list")
    public R<CrmPriceBookVO> getPriceBook(@PathVariable("id") Long id) {
        CrmPriceBook priceBook = crmPriceBookService.getById(id);
        return priceBook == null || !Integer.valueOf(0).equals(priceBook.getDeleted())
                ? R.fail("价目表不存在")
                : R.ok(CrmControllerConverter.toPriceBookVO(priceBook));
    }

    @SysLog("新增CRM价目表")
    @RepeatSubmit
    @PostMapping("/price-book")
    @SaCheckPermission("crm:price-book:add")
    public R<Void> addPriceBook(@RequestBody CrmPriceBookSaveDTO priceBook) {
        try {
            return R.result(crmPriceBookService.createPriceBook(CrmControllerConverter.toPriceBookEntity(priceBook)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改CRM价目表")
    @PutMapping("/price-book")
    @SaCheckPermission("crm:price-book:edit")
    public R<Void> editPriceBook(@RequestBody CrmPriceBookSaveDTO priceBook) {
        try {
            return R.result(crmPriceBookService.updatePriceBook(CrmControllerConverter.toPriceBookEntity(priceBook)));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除CRM价目表")
    @DeleteMapping("/price-book/{ids}")
    @SaCheckPermission("crm:price-book:remove")
    public R<Void> removePriceBooks(@PathVariable("ids") List<Long> ids) {
        List<CrmPriceBook> updates = new ArrayList<>();
        for (Long id : ids) {
            CrmPriceBook priceBook = new CrmPriceBook();
            priceBook.setPriceBookId(id);
            priceBook.setDeleted(1);
            updates.add(priceBook);
        }
        crmPriceBookService.updateBatchById(updates);
        return R.ok();
    }

    @GetMapping("/price-book/{id}/entries")
    @SaCheckPermission("crm:price-book:list")
    public R<List<CrmPriceBookEntryVO>> listPriceBookEntries(
            @PathVariable("id") Long id,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) String status) {
        try {
            return R.ok(CrmControllerConverter.mapList(
                    priceBookEntryService.listByPriceBook(id, keyword, status),
                    CrmControllerConverter::toPriceBookEntryVO));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("新增价目表明细")
    @RepeatSubmit
    @PostMapping("/price-book/{id}/entries")
    @SaCheckPermission("crm:price-book:edit")
    public R<CrmPriceBookEntryVO> addPriceBookEntry(@PathVariable("id") Long id,
                                                    @RequestBody CrmPriceBookEntryDTO dto) {
        try {
            return R.ok(CrmControllerConverter.toPriceBookEntryVO(priceBookEntryService.upsertEntry(
                    id, dto.getProductId(), dto.getListPrice(), dto.getMinDiscountRate(), dto.getStatus(), dto.getRemark())));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("修改价目表明细")
    @PutMapping("/price-book/{id}/entries")
    @SaCheckPermission("crm:price-book:edit")
    public R<CrmPriceBookEntryVO> updatePriceBookEntry(@PathVariable("id") Long id,
                                                       @RequestBody CrmPriceBookEntryDTO dto) {
        try {
            return R.ok(CrmControllerConverter.toPriceBookEntryVO(priceBookEntryService.upsertEntry(
                    id, dto.getProductId(), dto.getListPrice(), dto.getMinDiscountRate(), dto.getStatus(), dto.getRemark())));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    @SysLog("删除价目表明细")
    @DeleteMapping("/price-book/{id}/entries/{entryId}")
    @SaCheckPermission("crm:price-book:edit")
    public R<Void> removePriceBookEntry(@PathVariable("id") Long id,
                                        @PathVariable("entryId") List<Long> entryIds) {
        try {
            return R.result(priceBookEntryService.removeEntries(id, entryIds));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }
}
