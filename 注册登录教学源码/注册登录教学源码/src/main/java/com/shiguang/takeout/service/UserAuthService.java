package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.dto.UserLoginDTO;
import com.shiguang.takeout.entity.User;
import com.shiguang.takeout.mapper.UserMapper;
import com.shiguang.takeout.vo.UserLoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 用户端登录：手机号 + 短信验证码
 *
 * 这个类是全篇最值得看的一段代码：注册和登录被合并成了同一个方法。
 *
 * 为什么可以合并？
 *   手机号 + 验证码的方式里，「能不能证明这个手机号是你的」这一步，
 *   登录和注册是完全一样的。既然已经验证过了，就没必要再让用户填一次表单。
 *
 * 流程：
 *   验证码对不对 → 按手机号查人 → 查不到就插入 → 签发令牌
 */
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private static final long CODE_EXPIRE_MILLIS = 5 * 60 * 1000L;

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;

    /** 验证码只保存在服务端，不随接口返回给前端。 */
    private final ConcurrentMap<String, VerificationCode> verificationCodes = new ConcurrentHashMap<>();

    private final Random random = new Random();

    /**
     * 生成并保存验证码。
     *
     * 教学项目暂时把验证码打印到控制台，代替调用短信服务。
     * 生产环境应接入短信服务商，并把验证码存入 Redis 后设置过期时间。
     */
    public void sendCode(String phone) {
        if (phone == null || !phone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException("手机号格式不正确");
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        long expiresAt = System.currentTimeMillis() + CODE_EXPIRE_MILLIS;
        verificationCodes.put(phone, new VerificationCode(code, expiresAt));

        System.out.println("【瑞吉外卖】手机号 " + phone + " 的验证码：" + code + "（5 分钟内有效）");
    }

    /**
     * 登录 / 注册
     */
    public UserLoginVO login(UserLoginDTO dto) {
        // ① 校验验证码；校验成功后立即失效，避免重复使用
        verifyCode(dto.getPhone(), dto.getCode());

        // ② 按手机号查人
        User user = userMapper.getByPhone(dto.getPhone());
        boolean isNew = false;

        // ③ 查不到 —— 这就是新用户，就地完成注册
        if (user == null) {
            user = new User();
            user.setPhone(dto.getPhone());
            // 昵称自动生成：食光用户 + 手机后四位，例如「食光用户1111」
            user.setName("食光用户" + dto.getPhone().substring(7));
            userMapper.insert(user);
            isNew = true;
        }

        // ④ 签发用户端令牌（用 user-secret，管理端接口验不过）
        String token = jwtUtil.createUserToken(user.getId());
        return new UserLoginVO(token, user.getId(), user.getPhone(), user.getName(), isNew);
    }

    private void verifyCode(String phone, String code) {
        VerificationCode saved = verificationCodes.get(phone);

        if (saved == null || saved.expiresAt() < System.currentTimeMillis()) {
            verificationCodes.remove(phone);
            throw new BusinessException("验证码已失效，请重新获取");
        }

        if (!saved.code().equals(code)) {
            throw new BusinessException("验证码不正确");
        }

        // 验证码只能使用一次
        verificationCodes.remove(phone);
    }

    public User getById(Long id) {
        return userMapper.getById(id);
    }

    private record VerificationCode(String code, long expiresAt) {
    }
}