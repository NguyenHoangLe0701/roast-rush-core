package com.roastrush.order.application.service;

import com.roastrush.common.dto.PageResponse;
import com.roastrush.order.application.dto.AdminAuditLogDto;
import com.roastrush.order.application.dto.CreateAuditLogRequest;
import com.roastrush.order.domain.entity.AdminAuditLogEntity;
import com.roastrush.order.domain.repository.AdminAuditLogRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AdminAuditLogService {

    private final AdminAuditLogRepository adminAuditLogRepository;

    @Transactional
    public AdminAuditLogDto record(
            String actorId,
            String actorEmail,
            String action,
            String targetType,
            String targetId,
            String summary,
            String beforeValue,
            String afterValue
    ) {
        AdminAuditLogEntity entity = AdminAuditLogEntity.builder()
                .id("aud-" + UUID.randomUUID().toString().substring(0, 8))
                .actorId(StringUtils.hasText(actorId) ? actorId : "admin")
                .actorEmail(StringUtils.hasText(actorEmail) ? actorEmail : "admin@roastrush.vn")
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .summary(summary)
                .beforeValue(beforeValue)
                .afterValue(afterValue)
                .build();
        return AdminAuditLogDto.from(adminAuditLogRepository.save(entity));
    }

    @Transactional
    public AdminAuditLogDto recordFromInternal(CreateAuditLogRequest req) {
        return record(
                req.getActorId(),
                req.getActorEmail(),
                req.getAction(),
                req.getTargetType(),
                req.getTargetId(),
                req.getSummary(),
                req.getBeforeValue(),
                req.getAfterValue()
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminAuditLogDto> listAuditLogsPage(
            int page,
            int size,
            String keyword,
            String targetType,
            String action
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Specification<AdminAuditLogEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(targetType) && !"ALL".equalsIgnoreCase(targetType.trim())) {
                predicates.add(cb.equal(cb.upper(root.get("targetType")), targetType.trim().toUpperCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(action) && !"ALL".equalsIgnoreCase(action.trim())) {
                predicates.add(cb.equal(cb.upper(root.get("action")), action.trim().toUpperCase(Locale.ROOT)));
            }
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("actorEmail")), pattern),
                        cb.like(cb.lower(root.get("action")), pattern),
                        cb.like(cb.lower(root.get("targetId")), pattern),
                        cb.like(cb.lower(root.get("summary")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<AdminAuditLogEntity> result = adminAuditLogRepository.findAll(spec, pageable);
        List<AdminAuditLogDto> content = result.getContent().stream().map(AdminAuditLogDto::from).toList();
        return PageResponse.of(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }
}

