package com.nagarbondhu.config;

import com.nagarbondhu.entity.enums.ComplaintCategory;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ComplaintMetricsRecorder {

    private final MeterRegistry meterRegistry;

    public void recordComplaintCreated(ComplaintCategory category) {
        String categoryTag = category != null ? category.name() : "UNKNOWN";
        Counter.builder("nagarbondhu_complaints_created_total")
                .description("Total number of civic complaints created, partitioned by category")
                .tag("category", categoryTag)
                .register(meterRegistry)
                .increment();
    }

    public void recordComplaintResolved(String teamName) {
        String teamTag = (teamName != null && !teamName.isBlank()) ? teamName.trim() : "UNASSIGNED";
        Counter.builder("nagarbondhu_complaints_resolved_total")
                .description("Total number of civic complaints resolved, partitioned by maintenance team")
                .tag("team", teamTag)
                .register(meterRegistry)
                .increment();
    }
}
