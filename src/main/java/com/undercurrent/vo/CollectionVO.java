package com.undercurrent.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 专辑/EP 与歌单统一出参 */
@Data
public class CollectionVO {
    private Long id;
    private String kind;
    private String title;
    private String description;
    private String cover;
    private String visibility;
    private Integer trackCount;
    private Integer totalDuration;
    private Integer likesCount;
    private Boolean liked;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean hasTrack;
    private List<String> covers;
    private UserVO owner;
    private LocalDateTime createdAt;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<TrackVO> tracks;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<UserVO> likers;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<CollectionVO> moreByOwner;
}
