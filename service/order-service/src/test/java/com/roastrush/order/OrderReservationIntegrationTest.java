package com.roastrush.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.order.application.dto.BulkUpdateOrderStatusRequest;
import com.roastrush.order.application.dto.CreateReservationOrderRequest;
import com.roastrush.order.domain.entity.OrderEntity;
import com.roastrush.order.domain.entity.StockReservationEntity;
import com.roastrush.order.domain.model.OrderStatus;
import com.roastrush.order.domain.model.ReservationStatus;
import com.roastrush.order.domain.repository.OrderRepository;
import com.roastrush.order.domain.repository.StockReservationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderReservationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private StockReservationRepository reservationRepository;

    @Test
    @DisplayName("1. Create 15-minute reservation returns HOLDING status and generated orderCode")
    void createReservation_returnsHoldingOrderAndToken() throws Exception {
        CreateReservationOrderRequest req = CreateReservationOrderRequest.builder()
                .userId("usr-01")
                .skuId("PNM-GEISHA-250G-WB")
                .quantity(1)
                .recipientName("Nguyễn Minh Quân")
                .recipientPhone("0908123456")
                .streetAddress("68 Nguyễn Huệ, Quận 1, TP.HCM")
                .totalPayableVnd(890000L)
                .ttlMinutes(15)
                .build();

        mockMvc.perform(post("/api/v1/orders/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.orderStatus").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.data.reservationStatus").value("HOLDING"));
    }

    @Test
    @DisplayName("2. Overdue reservation sweep automatically expires HOLDING reservations & unpaid orders")
    void overdueReservationSweep_marksReservationAndOrderExpired() throws Exception {
        String orderCode = "RR-EXP-01";
        orderRepository.save(OrderEntity.builder()
                .id("ord-exp-01")
                .orderCode(orderCode)
                .userId("usr-02")
                .recipientName("Trần Quá Hạn")
                .recipientPhone("0912000111")
                .streetAddress("10 Lê Lợi, Q.1")
                .totalPayableVnd(680000L)
                .status(OrderStatus.PENDING_PAYMENT)
                .build());

        reservationRepository.save(StockReservationEntity.builder()
                .id("res-exp-01")
                .reservationToken("RSV-EXP-01")
                .orderCode(orderCode)
                .skuId("ETH-ALO-250G-WB")
                .userId("usr-02")
                .quantity(1)
                .status(ReservationStatus.HOLDING)
                .expiresAt(Instant.now().minus(1, ChronoUnit.MINUTES))
                .build());

        mockMvc.perform(post("/api/v1/admin/reservations/sweep-expired")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expiredCount").value(1));

        StockReservationEntity updatedRes = reservationRepository.findById("res-exp-01").orElseThrow();
        OrderEntity updatedOrder = orderRepository.findByOrderCode(orderCode).orElseThrow();

        assertThat(updatedRes.getStatus()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(updatedOrder.getStatus()).isEqualTo(OrderStatus.EXPIRED);
    }

    @Test
    @DisplayName("3. Admin force release & bulk order status update transition states properly")
    void adminForceReleaseAndBulkOrderStatusUpdate_succeed() throws Exception {
        CreateReservationOrderRequest req = CreateReservationOrderRequest.builder()
                .userId("usr-03")
                .skuId("COL-CAUCA-250G-WB")
                .quantity(2)
                .recipientName("Lê Thu Hà")
                .recipientPhone("0987654321")
                .streetAddress("45 Lý Thường Kiệt, Hà Nội")
                .totalPayableVnd(1120000L)
                .build();

        MvcResult result = mockMvc.perform(post("/api/v1/orders/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode dataNode = objectMapper.readTree(result.getResponse().getContentAsString()).at("/data");
        String reservationId = dataNode.get("reservationId").asText();
        String orderCode = dataNode.get("orderCode").asText();

        mockMvc.perform(post("/api/v1/admin/reservations/{id}/release", reservationId)
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RELEASED"));

        BulkUpdateOrderStatusRequest bulkReq = BulkUpdateOrderStatusRequest.builder()
                .orderCodes(List.of(orderCode))
                .status(OrderStatus.ROASTING_PACKING)
                .build();

        mockMvc.perform(post("/api/v1/admin/orders/bulk-status")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bulkReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(1));

        OrderEntity updatedOrder = orderRepository.findByOrderCode(orderCode).orElseThrow();
        assertThat(updatedOrder.getStatus()).isEqualTo(OrderStatus.ROASTING_PACKING);
    }

    @Test
    @DisplayName("4. Analytics overview & internal mark-paid callback enforce RBAC and internal secret")
    void analyticsOverviewAndMarkPaid_succeed() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/admin/analytics/overview?range=7D")
                        .header("X-User-Role", "CUSTOMER")
                        .header("X-User-Email", "minhquan@roastrush.vn"))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/admin/analytics/overview?range=7D")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dailyRevenue").isArray())
                .andExpect(jsonPath("$.data.originBreakdown").isArray());

        CreateReservationOrderRequest req = CreateReservationOrderRequest.builder()
                .userId("usr-04")
                .skuId("PNM-GEISHA-250G-WB")
                .quantity(1)
                .recipientName("Phạm Thanh Toán")
                .recipientPhone("0903334445")
                .streetAddress("12 Nguyễn Huệ")
                .totalPayableVnd(890000L)
                .build();

        MvcResult res = mockMvc.perform(post("/api/v1/orders/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        String orderCode = objectMapper.readTree(res.getResponse().getContentAsString()).at("/data/orderCode").asText();

        mockMvc.perform(post("/api/v1/internal/orders/{orderCode}/mark-paid", orderCode))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/internal/orders/{orderCode}/mark-paid", orderCode)
                        .header("X-Internal-Secret", "roastrush-local-internal-dev"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));
    }

    @Test
    @DisplayName("5. Customer can list /orders/my, cancel an order releasing reservation, and analytics computes real totals")
    void customerOrdersMyCancelAndRealAnalytics_succeed() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/orders/my")
                        .param("userId", "cus-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].orderCode").value("RR1118-8821"));

        CreateReservationOrderRequest req = CreateReservationOrderRequest.builder()
                .userId("cus-cancel-test")
                .skuId("VNM-CAUDAT-250G-WB")
                .quantity(1)
                .recipientName("Khách Hủy Đơn")
                .recipientPhone("0909111222")
                .streetAddress("123 Lê Lợi")
                .province("Đà Nẵng")
                .deliveryNote("Giao buổi sáng")
                .totalPayableVnd(340000L)
                .build();

        MvcResult created = mockMvc.perform(post("/api/v1/orders/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(created.getResponse().getContentAsString()).at("/data");
        String orderCode = data.get("orderCode").asText();
        String reservationId = data.get("reservationId").asText();

        // Wrong user cannot inspect or cancel someone else's order
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/orders/{orderCode}", orderCode)
                        .header("X-User-Id", "other-user")
                        .header("X-User-Role", "CUSTOMER"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/orders/{orderCode}/cancel", orderCode)
                        .header("X-User-Id", "other-user")
                        .header("X-User-Role", "CUSTOMER"))
                .andExpect(status().isForbidden());

        // Owner updates checkout details in-place (prevents duplicate Flash Sale orders)
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/v1/orders/{orderCode}/checkout-details", orderCode)
                        .header("X-User-Id", "cus-cancel-test")
                        .header("X-User-Role", "CUSTOMER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recipientName\":\"Khách Đã Đổi Tên\",\"recipientPhone\":\"0909111222\",\"streetAddress\":\"456 Nguyễn Trãi\",\"province\":\"TP. Hồ Chí Minh\",\"deliveryNote\":\"Giao buổi sáng\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shippingAddress.recipientName").value("Khách Đã Đổi Tên"))
                .andExpect(jsonPath("$.data.shippingAddress.streetAddress").value("456 Nguyễn Trãi"));

        // Internal order lookup requires X-Internal-Secret
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/internal/orders/{orderCode}", orderCode))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/internal/orders/{orderCode}", orderCode)
                        .header("X-Internal-Secret", "roastrush-local-internal-dev"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderCode").value(orderCode));

        // Owner cancels order -> releases reservation & prevents double cancel
        mockMvc.perform(post("/api/v1/orders/{orderCode}/cancel", orderCode)
                        .header("X-User-Id", "cus-cancel-test")
                        .header("X-User-Role", "CUSTOMER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.shippingAddress.province").value("TP. Hồ Chí Minh"))
                .andExpect(jsonPath("$.data.shippingAddress.deliveryNote").value("Giao buổi sáng"));

        mockMvc.perform(post("/api/v1/orders/{orderCode}/cancel", orderCode)
                        .header("X-User-Id", "cus-cancel-test")
                        .header("X-User-Role", "CUSTOMER"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ORDER_CANNOT_CANCEL"));

        assertThat(reservationRepository.findById(reservationId).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.RELEASED);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/admin/analytics/overview?range=7D")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRevenueVnd").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2200000)));
    }

    @Test
    @DisplayName("6. Admin orders pagination, internal mark-refunded & audit log recording succeed")
    void adminOrdersPaginationMarkRefundedAndAuditLogs_succeed() throws Exception {
        CreateReservationOrderRequest req = CreateReservationOrderRequest.builder()
                .userId("cus-audit-01")
                .skuId("VNM-CAUDAT-250G-WB")
                .quantity(1)
                .recipientName("Phạm Kiểm Thử")
                .recipientPhone("0901234567")
                .streetAddress("12 Nguyễn Huệ, Q.1")
                .totalPayableVnd(340000L)
                .build();

        MvcResult created = mockMvc.perform(post("/api/v1/orders/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        String orderCode = objectMapper.readTree(created.getResponse().getContentAsString())
                .at("/data/orderCode").asText();

        // Admin status change generates audit log
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch("/api/v1/admin/orders/{orderCode}/status", orderCode)
                        .header("X-User-Id", "adm-01")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PAID\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));

        // Paginated admin orders query
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/admin/orders")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn")
                        .param("page", "0")
                        .param("size", "1")
                        .param("status", "PAID"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pageNumber").value(0))
                .andExpect(jsonPath("$.data.pageSize").value(1))
                .andExpect(jsonPath("$.data.totalElements", org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        // Paginated audit logs contains ORDER_STATUS_UPDATED
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/admin/audit-logs")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "admin@roastrush.vn")
                        .param("page", "0")
                        .param("size", "10")
                        .param("targetType", "ORDER")
                        .param("keyword", orderCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements", org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.content[0].action").value("ORDER_STATUS_UPDATED"));

        // Internal mark-refunded updates order to REFUNDED
        mockMvc.perform(post("/api/v1/internal/orders/{orderCode}/mark-refunded", orderCode)
                        .header("X-Internal-Secret", "roastrush-local-internal-dev"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REFUNDED"));
    }
}

