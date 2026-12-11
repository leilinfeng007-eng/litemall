package org.linlinjava.litemall.wx.web;

import com.github.pagehelper.PageHelper;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.linlinjava.litemall.db.dao.LitemallGoodsMapper;
import org.linlinjava.litemall.db.domain.LitemallGoods;
import org.linlinjava.litemall.db.domain.LitemallGoodsExample;
import org.linlinjava.litemall.db.service.LitemallGoodsService;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * 商品列表价格区间过滤的纯单元测试，不启动 Spring、不连接数据库。
 */
public class GoodsPriceFilterTest {

    private LitemallGoodsExample capturedExample;
    private LitemallGoodsService goodsService;

    @Before
    public void setUp() throws Exception {
        LitemallGoodsMapper mapper = mock(LitemallGoodsMapper.class, new Answer<Object>() {
            @Override
            public Object answer(InvocationOnMock invocation) {
                if ("selectByExampleSelective".equals(invocation.getMethod().getName())) {
                    capturedExample = (LitemallGoodsExample) invocation.getArguments()[0];
                    return new ArrayList<LitemallGoods>();
                }
                return null;
            }
        });
        goodsService = new LitemallGoodsService();
        Field field = LitemallGoodsService.class.getDeclaredField("goodsMapper");
        field.setAccessible(true);
        field.set(goodsService, mapper);
    }

    @After
    public void tearDown() {
        PageHelper.clearPage();
    }

    @Test
    public void onlyPriceMinAddsLowerBoundToBothBranches() {
        goodsService.querySelective(null, null, null, null, null,
                new BigDecimal("100"), null, 1, 10, "add_time", "desc");

        List<LitemallGoodsExample.Criteria> branches = assertTwoBranches();
        for (LitemallGoodsExample.Criteria branch : branches) {
            assertPriceBound(branch, "retail_price >=", "100");
            assertFalse("不应出现零售价上界: " + branch.getCriteria(),
                    containsCondition(branch, "retail_price <="));
            assertOnSaleAndNotDeleted(branch);
        }
    }

    @Test
    public void onlyPriceMaxAddsUpperBoundToBothBranches() {
        goodsService.querySelective(null, null, null, null, null,
                null, new BigDecimal("200"), 1, 10, "add_time", "desc");

        List<LitemallGoodsExample.Criteria> branches = assertTwoBranches();
        for (LitemallGoodsExample.Criteria branch : branches) {
            assertPriceBound(branch, "retail_price <=", "200");
            assertFalse("不应出现零售价下界: " + branch.getCriteria(),
                    containsCondition(branch, "retail_price >="));
            assertOnSaleAndNotDeleted(branch);
        }
    }

    @Test
    public void bothBoundsAppliedToSameBranch() {
        goodsService.querySelective(null, null, null, null, null,
                new BigDecimal("100"), new BigDecimal("200"), 1, 10, "add_time", "desc");

        List<LitemallGoodsExample.Criteria> branches = assertTwoBranches();
        for (LitemallGoodsExample.Criteria branch : branches) {
            assertPriceBound(branch, "retail_price >=", "100");
            assertPriceBound(branch, "retail_price <=", "200");
            assertOnSaleAndNotDeleted(branch);
        }
    }

    @Test
    public void missingParamsProduceNoPriceCondition() {
        goodsService.querySelective(null, null, null, null, null,
                null, null, 1, 10, "add_time", "desc");

        List<LitemallGoodsExample.Criteria> branches = assertTwoBranches();
        for (LitemallGoodsExample.Criteria branch : branches) {
            assertFalse(containsCondition(branch, "retail_price >="));
            assertFalse(containsCondition(branch, "retail_price <="));
            assertOnSaleAndNotDeleted(branch);
        }
    }

    @Test
    public void negativeBoundsIgnoredByService() {
        goodsService.querySelective(null, null, null, null, null,
                new BigDecimal("-1"), new BigDecimal("-2"), 1, 10, "add_time", "desc");

        List<LitemallGoodsExample.Criteria> branches = assertTwoBranches();
        for (LitemallGoodsExample.Criteria branch : branches) {
            assertFalse(containsCondition(branch, "retail_price >="));
            assertFalse(containsCondition(branch, "retail_price <="));
        }
    }

    @Test
    public void zeroIsKeptAsValidBound() {
        goodsService.querySelective(null, null, null, null, null,
                new BigDecimal("0"), new BigDecimal("0"), 1, 10, "add_time", "desc");

        List<LitemallGoodsExample.Criteria> branches = assertTwoBranches();
        for (LitemallGoodsExample.Criteria branch : branches) {
            assertPriceBound(branch, "retail_price >=", "0");
            assertPriceBound(branch, "retail_price <=", "0");
        }
    }

    @Test
    public void parsePriceToleratesInvalidInput() {
        assertNull(WxGoodsController.parsePrice(null));
        assertNull(WxGoodsController.parsePrice(""));
        assertNull(WxGoodsController.parsePrice("   "));
        assertNull(WxGoodsController.parsePrice("abc"));
        assertNull(WxGoodsController.parsePrice("-1"));
        assertNull(WxGoodsController.parsePrice("-0.01"));

        BigDecimal zero = WxGoodsController.parsePrice("0");
        assertNotNull(zero);
        assertEquals(0, zero.compareTo(BigDecimal.ZERO));

        BigDecimal decimal = WxGoodsController.parsePrice(" 100.50 ");
        assertNotNull(decimal);
        assertEquals(0, decimal.compareTo(new BigDecimal("100.5")));
    }

    private List<LitemallGoodsExample.Criteria> assertTwoBranches() {
        assertNotNull("未捕获到查询条件对象", capturedExample);
        List<LitemallGoodsExample.Criteria> branches = capturedExample.getOredCriteria();
        assertEquals("应恰好存在 keywords 与 name 两个 OR 分支", 2, branches.size());
        return branches;
    }

    private void assertOnSaleAndNotDeleted(LitemallGoodsExample.Criteria branch) {
        assertTrue("缺少在售条件: " + branch.getCriteria(),
                containsCondition(branch, "is_on_sale ="));
        assertTrue("缺少未删除条件: " + branch.getCriteria(),
                containsCondition(branch, "deleted ="));
        assertEquals(Boolean.TRUE, conditionValue(branch, "is_on_sale ="));
        assertEquals(Boolean.FALSE, conditionValue(branch, "deleted ="));
    }

    private void assertPriceBound(LitemallGoodsExample.Criteria branch, String condition, String expected) {
        Object value = conditionValue(branch, condition);
        assertNotNull("分支缺少条件 " + condition + ": " + branch.getCriteria(), value);
        assertTrue("条件 " + condition + " 的值类型应为 BigDecimal",
                value instanceof BigDecimal);
        assertEquals("条件 " + condition + " 的值不正确", 0,
                ((BigDecimal) value).compareTo(new BigDecimal(expected)));
    }

    private boolean containsCondition(LitemallGoodsExample.Criteria branch, String condition) {
        for (LitemallGoodsExample.Criterion criterion : branch.getCriteria()) {
            if (condition.equals(criterion.getCondition())) {
                return true;
            }
        }
        return false;
    }

    private Object conditionValue(LitemallGoodsExample.Criteria branch, String condition) {
        for (LitemallGoodsExample.Criterion criterion : branch.getCriteria()) {
            if (condition.equals(criterion.getCondition())) {
                return criterion.getValue();
            }
        }
        return null;
    }
}
