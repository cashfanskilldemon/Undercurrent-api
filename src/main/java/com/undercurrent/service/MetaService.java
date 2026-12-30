package com.undercurrent.service;

import com.undercurrent.common.BoundedTtlCache;
import com.undercurrent.domain.Dict;
import com.undercurrent.mapper.MetaMapper;
import com.undercurrent.vo.MetaVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MetaService {

    private static final String KEY = "meta";
    private final MetaMapper metaMapper;
    private final BoundedTtlCache<String, MetaVO> cache = new BoundedTtlCache<>(4);

    /** 一次返回页面所有筛选项，服务端缓存 5 分钟 */
    public MetaVO load() {
        MetaVO cached = cache.get(KEY);
        if (cached != null) return cached;
        MetaVO vo = new MetaVO();
        vo.setGenres(metaMapper.selectGenres());
        vo.setCategories(metaMapper.selectCategories());
        vo.setTags(metaMapper.selectTags());

        // 「全部」是前端虚拟频道，这里补在首位
        List<Dict> channels = new ArrayList<>();
        Dict all = new Dict();
        all.setId(0);
        all.setName("全部");
        all.setSlug("all");
        all.setSortOrder(0);
        channels.add(all);
        channels.addAll(metaMapper.selectChannels());
        vo.setChannels(channels);
        cache.put(KEY, vo, 5 * 60_000L);
        return vo;
    }
}
