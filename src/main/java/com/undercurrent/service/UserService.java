package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.domain.User;
import com.undercurrent.domain.UserLink;
import com.undercurrent.dto.UpdateProfileRequest;
import com.undercurrent.dto.UserLinkRequest;
import com.undercurrent.mapper.NotificationMapper;
import com.undercurrent.mapper.UserLinkMapper;
import com.undercurrent.mapper.UserMapper;
import com.undercurrent.vo.UserLinkVO;
import com.undercurrent.vo.UserProfileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final UserLinkMapper userLinkMapper;
    private final NotificationMapper notificationMapper;
    private final UserSettingsService settingsService;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    private static final long MAX_AVATAR_BYTES = 8L * 1024 * 1024;
    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");

    public List<UserProfileVO> suggested(Long viewerId, String keyword, int limit) {
        return filterDiscoverable(userMapper.selectSuggested(viewerId, keyword, Math.min(50, Math.max(1, limit))), viewerId);
    }

    /** 合作者 / 不可见名单候选：最近聊天优先，其次关注，再按粉丝数 */
    public List<UserProfileVO> collaborators(Long viewerId, String keyword, int limit) {
        return userMapper.selectCollaborators(viewerId, keyword, Math.min(50, Math.max(1, limit)));
    }

    /** 推荐关注：按喜欢的风格 / 艺人重叠度排序 */
    public List<UserProfileVO> recommended(Long viewerId, int limit) {
        return filterDiscoverable(userMapper.selectRecommended(viewerId, Math.min(20, Math.max(1, limit))), viewerId);
    }

    private List<UserProfileVO> filterDiscoverable(List<UserProfileVO> list, Long viewerId) {
        if (list == null || list.isEmpty()) return List.of();
        Set<Long> ids = list.stream()
                .map(UserProfileVO::getId)
                .filter(id -> id != null && (viewerId == null || !viewerId.equals(id)))
                .collect(java.util.stream.Collectors.toSet());
        Map<Long, Map<String, Object>> batch = settingsService.loadMergedBatch(ids);
        return list.stream()
                .filter(u -> {
                    if (viewerId != null && viewerId.equals(u.getId())) return true;
                    Map<String, Object> s = batch.get(u.getId());
                    Object privacy = s == null ? null : s.get("privacy");
                    return !(privacy instanceof Map<?, ?> p && Boolean.FALSE.equals(p.get("allowDiscovery")));
                })
                .toList();
    }

    /** 粉丝列表（谁关注了他） */
    public List<UserProfileVO> followers(Long userId, Long viewerId, String keyword, int limit) {
        if ((viewerId == null || !viewerId.equals(userId)) && settingsService.hideFollowLists(userId)) {
            return List.of();
        }
        return userMapper.selectFollowers(userId, viewerId, keyword, Math.min(100, Math.max(1, limit)));
    }

    /** 关注列表（他关注了谁） */
    public List<UserProfileVO> following(Long userId, Long viewerId, String keyword, int limit) {
        if ((viewerId == null || !viewerId.equals(userId)) && settingsService.hideFollowLists(userId)) {
            return List.of();
        }
        return userMapper.selectFollowing(userId, viewerId, keyword, Math.min(100, Math.max(1, limit)));
    }

    public UserProfileVO detail(Long id, Long viewerId) {
        UserProfileVO vo = userMapper.selectProfile(id, viewerId);
        if (vo == null) {
            throw BusinessException.notFound("用户");
        }
        return withLinks(vo);
    }

    public UserProfileVO byHandle(String handle, Long viewerId) {
        UserProfileVO vo = userMapper.selectByHandle(handle, viewerId);
        if (vo == null) {
            throw BusinessException.notFound("用户");
        }
        return withLinks(vo);
    }

    /** 编辑自己的资料：只能改自己，昵称/简介/城市做长度与空白约束 */
    @Transactional
    public UserProfileVO updateProfile(Long id, UpdateProfileRequest req, Long viewerId) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (!viewerId.equals(id)) {
            throw new BusinessException(403, "只能编辑自己的资料");
        }
        UserProfileVO current = userMapper.selectProfile(id, viewerId);
        if (current == null) {
            throw BusinessException.notFound("用户");
        }
        String handle = trimToNull(req.getHandle());
        if (handle != null && !handle.matches("[a-zA-Z0-9_.]{3,20}")) {
            throw new BusinessException(400, "账号为 3-20 位字母、数字、下划线或点");
        }
        // 账号限制：30 天内最多改一次；改账号后登录账号也随之变化
        boolean handleChanged = handle != null && !handle.equalsIgnoreCase(current.getHandle());
        if (handleChanged) {
            Long owner = userMapper.findOwnerOfHandle(handle);
            if (owner != null && !owner.equals(id)) {
                throw new BusinessException(400, "该账号已被占用");
            }
            int used = userMapper.countHandleChangesSince(id, java.time.LocalDateTime.now().minusDays(30));
            if (used >= 1) {
                throw new BusinessException(400, "30 天内只能更改账号一次");
            }
        }
        String nickname = trimToNull(req.getNickname());
        if (nickname != null && nickname.length() > 40) {
            throw new BusinessException(400, "昵称最多 40 字");
        }
        String bio = trimToNull(req.getBio());
        if (bio != null && bio.length() > 200) {
            throw new BusinessException(400, "简介最多 200 字");
        }
        String city = trimToNull(req.getCity());
        if (city != null && city.length() > 40) {
            throw new BusinessException(400, "城市最多 40 字");
        }
        // 名字限制：14 天内最多改两次（参照 Threads / Instagram）
        boolean nameChanged = nickname != null && !nickname.equals(current.getName());
        if (nameChanged) {
            int used = userMapper.countNameChangesSince(id, java.time.LocalDateTime.now().minusDays(14));
            if (used >= 2) {
                throw new BusinessException(400, "14 天内只能更改名字两次");
            }
        }
        if (nickname != null || handleChanged || req.getBio() != null || req.getCity() != null) {
            // handle 只在真的变了时写入，避免重复覆盖
            userMapper.updateProfile(id, handleChanged ? handle : null, nickname, bio, city);
            if (nameChanged) {
                userMapper.insertNameChange(id);
            }
            if (handleChanged) {
                userMapper.insertHandleChange(id);
            }
        }
        return withLinks(userMapper.selectProfile(id, viewerId));
    }

    /** 上传头像：图片解码与落盘不在事务内占用连接 */
    public UserProfileVO uploadAvatar(Long id, com.undercurrent.dto.AvatarUploadRequest req, Long viewerId) {
        assertSelf(id, viewerId);
        java.awt.image.BufferedImage image = decodeAndScaleImage(req, 512, false, "头像");
        try {
            Path dir = Paths.get(uploadDir, "avatars");
            Files.createDirectories(dir);
            Path target = dir.resolve(id + ".png");
            javax.imageio.ImageIO.write(image, "png", target.toFile());
        } catch (IOException e) {
            throw new BusinessException(500, "头像保存失败: " + e.getMessage());
        }
        String avatar = "/avatars/" + id + ".png?t=" + System.currentTimeMillis();
        userMapper.updateAvatar(id, avatar);
        return withLinks(userMapper.selectProfile(id, viewerId));
    }

    /** 移除头像：删文件并清空数据库路径，回退到色块占位 */
    @Transactional
    public UserProfileVO removeAvatar(Long id, Long viewerId) {
        assertSelf(id, viewerId);
        try {
            Files.deleteIfExists(Paths.get(uploadDir, "avatars", id + ".png"));
            Files.deleteIfExists(Paths.get(uploadDir, "avatars", id + ".jpg"));
        } catch (IOException ignored) {
            // 文件已不存在也算移除成功
        }
        userMapper.updateAvatar(id, null);
        return withLinks(userMapper.selectProfile(id, viewerId));
    }

    /** 上传主页背景图：图片解码与落盘不在事务内占用连接 */
    public UserProfileVO uploadBanner(Long id, com.undercurrent.dto.AvatarUploadRequest req, Long viewerId) {
        assertSelf(id, viewerId);
        java.awt.image.BufferedImage image = decodeAndScaleImage(req, 1600, true, "背景图片");
        try {
            Path dir = Paths.get(uploadDir, "banners");
            Files.createDirectories(dir);
            Path target = dir.resolve(id + ".jpg");
            javax.imageio.ImageIO.write(image, "jpg", target.toFile());
        } catch (IOException e) {
            throw new BusinessException(500, "背景图片保存失败: " + e.getMessage());
        }
        String banner = "/banners/" + id + ".jpg?t=" + System.currentTimeMillis();
        userMapper.updateBanner(id, banner);
        return withLinks(userMapper.selectProfile(id, viewerId));
    }

    /** 移除主页背景图 */
    @Transactional
    public UserProfileVO removeBanner(Long id, Long viewerId) {
        assertSelf(id, viewerId);
        try {
            Files.deleteIfExists(Paths.get(uploadDir, "banners", id + ".jpg"));
            Files.deleteIfExists(Paths.get(uploadDir, "banners", id + ".png"));
        } catch (IOException ignored) {
            // 文件已不存在也算移除成功
        }
        userMapper.updateBanner(id, null);
        return withLinks(userMapper.selectProfile(id, viewerId));
    }

    private java.awt.image.BufferedImage decodeAndScaleImage(
            com.undercurrent.dto.AvatarUploadRequest req, int maxLimit, boolean opaqueRgb, String label) {
        if (req == null || req.getData() == null || req.getData().isBlank()) {
            throw new BusinessException(400, "请选择图片");
        }
        String data = req.getData();
        int comma = data.indexOf(',');
        if (data.startsWith("data:") && comma > 0) {
            String head = data.substring(5, comma).toLowerCase();
            int semi = head.indexOf(';');
            String mime = semi >= 0 ? head.substring(0, semi) : head;
            if (!ALLOWED_TYPES.contains(mime)) {
                throw new BusinessException(400, "只支持 JPG / PNG / WebP / GIF");
            }
            data = data.substring(comma + 1);
        }
        byte[] bytes;
        try {
            bytes = java.util.Base64.getDecoder().decode(data);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(400, "图片数据格式错误");
        }
        if (bytes.length == 0 || bytes.length > MAX_AVATAR_BYTES) {
            throw new BusinessException(400, label + "不能超过 8MB");
        }
        java.awt.image.BufferedImage image;
        try {
            image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(bytes));
        } catch (IOException e) {
            image = null;
        }
        if (image == null) {
            throw new BusinessException(400, "图片无法识别");
        }
        int w = image.getWidth();
        int h = image.getHeight();
        int maxSide = Math.max(w, h);
        int tw = maxSide > maxLimit ? Math.max(1, (int) Math.round(w * (double) maxLimit / maxSide)) : w;
        int th = maxSide > maxLimit ? Math.max(1, (int) Math.round(h * (double) maxLimit / maxSide)) : h;
        if (maxSide > maxLimit || (opaqueRgb && image.getType() != java.awt.image.BufferedImage.TYPE_INT_RGB)) {
            java.awt.Image scaled = maxSide > maxLimit
                    ? image.getScaledInstance(tw, th, java.awt.Image.SCALE_SMOOTH)
                    : image;
            int type = opaqueRgb
                    ? java.awt.image.BufferedImage.TYPE_INT_RGB
                    : java.awt.image.BufferedImage.TYPE_INT_ARGB;
            java.awt.image.BufferedImage out = new java.awt.image.BufferedImage(tw, th, type);
            java.awt.Graphics2D g = out.createGraphics();
            if (opaqueRgb) {
                g.setColor(java.awt.Color.BLACK);
                g.fillRect(0, 0, tw, th);
            }
            g.drawImage(scaled, 0, 0, null);
            g.dispose();
            image = out;
        }
        return image;
    }

    /** 个人主页链接列表 */
    public List<UserLinkVO> listLinks(Long id, Long viewerId) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (!viewerId.equals(id)) {
            throw new BusinessException(403, "只能查看自己的链接");
        }
        return userLinkMapper.selectByUser(id);
    }

    /** 添加主页链接，最多 8 条 */
    @Transactional
    public UserLinkVO addLink(Long id, UserLinkRequest req, Long viewerId) {
        assertSelf(id, viewerId);
        if (req == null) {
            throw new BusinessException(400, "请填写链接");
        }
        if (userLinkMapper.countByUser(id) >= 8) {
            throw new BusinessException(400, "最多添加 8 条链接");
        }
        String url = normalizeUrl(req.getUrl());
        String title = trimToNull(req.getTitle());
        if (title != null && title.length() > 40) {
            throw new BusinessException(400, "标题最多 40 字");
        }
        UserLink link = new UserLink();
        link.setUserId(id);
        link.setUrl(url);
        link.setTitle(title);
        link.setSortOrder(userLinkMapper.countByUser(id));
        userLinkMapper.insert(link);
        return userLinkMapper.selectByUser(id).stream()
                .filter(l -> l.getId().equals(link.getId()))
                .findFirst()
                .orElse(null);
    }

    /** 删除自己的主页链接 */
    @Transactional
    public void removeLink(Long id, Long linkId, Long viewerId) {
        assertSelf(id, viewerId);
        if (userLinkMapper.deleteById(linkId, id) == 0) {
            throw BusinessException.notFound("链接");
        }
    }

    private UserProfileVO withLinks(UserProfileVO vo) {
        if (vo != null) {
            vo.setLinks(userLinkMapper.selectByUser(vo.getId()));
        }
        return vo;
    }

    private String normalizeUrl(String raw) {
        String url = trimToNull(raw);
        if (url == null) {
            throw new BusinessException(400, "请输入网址");
        }
        if (!url.matches("(?i)^https?://.+")) {
            url = "https://" + url;
        }
        try {
            URI uri = new URI(url);
            String host = uri.getHost();
            if (host == null || host.isBlank()
                    || (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()))) {
                throw new BusinessException(400, "网址格式不正确");
            }
        } catch (URISyntaxException e) {
            throw new BusinessException(400, "网址格式不正确");
        }
        if (url.length() > 500) {
            throw new BusinessException(400, "网址太长");
        }
        return url;
    }

    private void assertSelf(Long id, Long viewerId) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (!viewerId.equals(id)) {
            throw new BusinessException(403, "只能编辑自己的资料");
        }
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /** 关注切换，返回最新关注态与粉丝数 */
    @Transactional
    public Map<String, Object> toggleFollow(Long targetId, Long viewerId) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (targetId == null || userMapper.selectProfile(targetId, viewerId) == null) {
            throw BusinessException.notFound("用户");
        }
        if (targetId.equals(viewerId)) {
            throw new BusinessException(400, "不能关注自己");
        }
        if (userMapper.existsBlockEither(viewerId, targetId) > 0) {
            throw new BusinessException(403, "由于拉黑关系，无法关注该用户");
        }
        boolean following = userMapper.existsFollow(viewerId, targetId) > 0;
        Map<String, Object> r = new LinkedHashMap<>();
        if (following) {
            if (userMapper.deleteFollow(viewerId, targetId) > 0) {
                userMapper.addFollowerCount(targetId, -1);
                userMapper.addFollowingCount(viewerId, -1);
            }
            r.put("followed", false);
            r.put("requested", false);
        } else if (settingsService.isPrivateAccount(targetId)) {
            if (settingsService.hasFollowRequest(viewerId, targetId)) {
                settingsService.deleteFollowRequest(viewerId, targetId);
                r.put("requested", false);
            } else {
                settingsService.upsertFollowRequest(viewerId, targetId);
                r.put("requested", true);
                if (settingsService.canNotify(targetId, "follow")) {
                    notificationMapper.insert(targetId, viewerId, "follow", "申请关注你，请前往设置审核", "/settings");
                }
            }
            r.put("followed", false);
        } else {
            if (userMapper.insertFollow(viewerId, targetId) > 0) {
                userMapper.addFollowerCount(targetId, 1);
                userMapper.addFollowingCount(viewerId, 1);
                if (settingsService.canNotify(targetId, "follow")) {
                    UserProfileVO actor = userMapper.selectProfile(viewerId, null);
                    String href = actor != null && actor.getHandle() != null ? "/u/" + actor.getHandle() : "/me";
                    notificationMapper.insert(targetId, viewerId, "follow", "关注了你", href);
                }
            }
            r.put("followed", true);
            r.put("requested", false);
        }
        UserProfileVO fresh = userMapper.selectProfile(targetId, viewerId);
        r.put("followers", fresh != null ? fresh.getFollowers() : 0);
        return r;
    }

    public List<Long> followeeIds(Long viewerId) {
        if (viewerId == null) {
            return List.of();
        }
        return userMapper.selectFolloweeIds(viewerId);
    }

    /** 拉黑用户：同时清理双向关注关系 */
    @Transactional
    public Map<String, Object> blockUser(Long targetId, Long viewerId) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (targetId == null || targetId.equals(viewerId)) {
            throw new BusinessException(400, "无法拉黑自己");
        }
        if (userMapper.selectProfile(targetId, viewerId) == null) {
            throw BusinessException.notFound("用户");
        }
        userMapper.insertBlock(viewerId, targetId);
        if (userMapper.deleteFollow(viewerId, targetId) > 0) {
            userMapper.addFollowerCount(targetId, -1);
            userMapper.addFollowingCount(viewerId, -1);
        }
        if (userMapper.deleteFollow(targetId, viewerId) > 0) {
            userMapper.addFollowerCount(viewerId, -1);
            userMapper.addFollowingCount(targetId, -1);
        }
        return Map.of("blocked", true);
    }

    @Transactional
    public Map<String, Object> unblockUser(Long targetId, Long viewerId) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        userMapper.deleteBlock(viewerId, targetId);
        return Map.of("blocked", false);
    }

    /** 不看他：单向从信息流与日常中屏蔽，不解除关注 */
    @Transactional
    public Map<String, Object> muteUser(Long targetId, Long viewerId) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (targetId == null || targetId.equals(viewerId)) {
            throw new BusinessException(400, "无法对自己执行此操作");
        }
        userMapper.insertMute(viewerId, targetId);
        return Map.of("muted", true);
    }

    @Transactional
    public Map<String, Object> unmuteUser(Long targetId, Long viewerId) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        userMapper.deleteMute(viewerId, targetId);
        return Map.of("muted", false);
    }

    public List<UserProfileVO> listBlocked(Long viewerId) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        return userMapper.selectBlockedUsers(viewerId);
    }

    public Map<String, Boolean> getNotifyPrefs(Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        String raw = userMapper.selectMutedNotify(userId);
        String padded = "," + (raw == null ? "" : raw) + ",";
        Map<String, Boolean> out = new LinkedHashMap<>();
        out.put("like", !padded.contains(",like,"));
        out.put("reply", !padded.contains(",reply,"));
        out.put("follow", !padded.contains(",follow,"));
        return out;
    }

    @Transactional
    public Map<String, Boolean> updateNotifyPrefs(Long userId, Map<String, Boolean> body) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Map<String, Boolean> current = getNotifyPrefs(userId);
        if (body != null) {
            for (String k : List.of("like", "reply", "follow")) {
                if (body.containsKey(k) && body.get(k) != null) {
                    current.put(k, body.get(k));
                }
            }
        }
        List<String> muted = new java.util.ArrayList<>();
        for (Map.Entry<String, Boolean> e : current.entrySet()) {
            if (!Boolean.TRUE.equals(e.getValue())) muted.add(e.getKey());
        }
        userMapper.updateMutedNotify(userId, muted.isEmpty() ? null : String.join(",", muted));
        return current;
    }

    public void deactivateAccount(Long userId, String password) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        String hash = userMapper.selectPasswordHash(userId);
        if (hash == null) {
            throw BusinessException.notFound("用户");
        }
        if (password == null || password.isEmpty()
                || !com.undercurrent.common.PasswordHasher.matches(password, hash)) {
            throw new BusinessException(400, "当前密码不正确");
        }
        userMapper.deactivateUser(userId);
    }

    /** 新注册用户 / 没走过引导的老用户返回 true，前端据此先跳 /onboarding */
    public boolean needsOnboarding(Long userId) {
        if (userId == null) {
            return false;
        }
        User user = userMapper.selectOnboardingState(userId);
        return user == null || user.getOnboardedAt() == null;
    }
}
