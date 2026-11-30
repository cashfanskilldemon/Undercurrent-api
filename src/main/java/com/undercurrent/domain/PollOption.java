package com.undercurrent.domain;

import lombok.Data;

/** 投票选项 */
@Data
public class PollOption {
    private Long id;
    private Long pollId;
    private String label;
    private Integer sortOrder;
    private Integer votes;
}
