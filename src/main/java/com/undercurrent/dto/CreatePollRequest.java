package com.undercurrent.dto;

import lombok.Data;
import java.util.List;

/** 随发帖创建的投票 */
@Data
public class CreatePollRequest {
    private Integer durationH;
    private List<String> options;
}
