package com.dodibo.learncore.elearningcore.follow_up.dto;

import com.dodibo.learncore.common.dto.PaginationQuery;
import lombok.Getter;
import lombok.Setter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@Getter
@Setter
public class FindFollowUpQuery extends PaginationQuery {

    /** Every student when missing. */
    private FollowUpStatus status;

    /** The order never changes: the students who need a message first. */
    @Override
    public Pageable toPageable() {
        return PageRequest.of(getPage(), getSize());
    }
}
