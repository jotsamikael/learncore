package com.dodibo.learncore.elearningcore.question_report.dto;

import com.dodibo.learncore.common.dto.PaginationQuery;
import com.dodibo.learncore.elearningcore.question_report.enums.ReportStatus;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@Getter
@Setter
public class FindReportsQuery extends PaginationQuery {

    private ReportStatus status = ReportStatus.OPEN;

    /** The order never changes: the most reported questions first. */
    @Override
    public Pageable toPageable() {
        return PageRequest.of(getPage(), getSize());
    }
}
