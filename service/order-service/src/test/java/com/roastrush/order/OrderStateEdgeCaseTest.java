package com.roastrush.order;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderStateEdgeCaseTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private StockReservationRepository reservationRepository;

    private String createSampleOrder(String userId) throws Exception {
        CreateReservationOrderRequest req = CreateReservationOrderRequest.builder()
                .userId(userId)
                .skuId("PNM-GEISHA-250G-WB")
                .quantity(1)
                .recipientName("Edge Case Tester")
                .recipientPhone("0908123456")
                .streetAddress("123 Nguyen Hue")
                .totalPayableVnd(890000L)
                .build();

        MvcResult res = mockMvc.perform(post("/api/v1/orders/reserve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(res.getResponse().getContentAsString()).at("/data/orderCode").asText();
    }

    @Test
    @DisplayName("[ORD-010] Reject cancelling an order already in SHIPPING status")
    void cancelShippedOrder_isRejected() throws Exception {
        String orderCode = createSampleOrder("usr-edge-01");
        OrderEntity order = orderRepository.findByOrderCode(orderCode).orElseThrow();
        order.setStatus(OrderStatus.SHIPPING);
        orderRepository.save(order);

        mockMvc.perform(post("/api/v1/orders/{orderCode}/cancel", orderCode)
                        .header("X-User-Role", "CUSTOMER"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("[ORD-011] Reject invalid state jump PENDING_PAYMENT -> SHIPPING")
    void invalidJumpPendingToShipping_isRejected() throws Exception {
        String orderCode = createSampleOrder("usr-edge-02");

        mockMvc.perform(patch("/api/v1/admin/orders/{orderCode}/status", orderCode)
                        .header("X-User-Role", "ADMIN")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHIPPING\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("[FLASH-026] Reject releasing a reservation already CONFIRMED")
    void releaseConfirmedReservation_isRejected() throws Exception {
        String orderCode = createSampleOrder("usr-edge-03");
        StockReservationEntity reservation = reservationRepository.findByOrderCode(orderCode).orElseThrow();
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservationRepository.save(reservation);

        mockMvc.perform(post("/api/v1/reservations/{id}/cancel", reservation.getId())
                        .header("X-User-Role", "CUSTOMER"))
                .andExpect(status().is4xxClientError());
    }
}
