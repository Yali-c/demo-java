package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.dto.AdminLoginDTO;
import com.shiguang.takeout.dto.PasswordDTO;
import com.shiguang.takeout.entity.Employee;
import com.shiguang.takeout.mapper.EmployeeMapper;
import com.shiguang.takeout.vo.AdminLoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 管理端账号业务：登录、新增账号、改密码、员工列表、批量停用
 */
@Service
@RequiredArgsConstructor
public class EmployeeService {

    /** 新增账号时的默认密码 */
    private static final String DEFAULT_PASSWORD = "123456";

    private final EmployeeMapper employeeMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /**
     * 登录：四道关卡，缺一不可
     *
     * ① 账号存在吗
     * ② 密码对得上吗
     * ③ 账号被停用了吗
     * ④ 签发令牌
     *
     * 注意 ① 和 ② 的报错文案完全一样 —— 这是刻意的。
     * 如果 ① 提示「账号不存在」、② 提示「密码错误」，攻击者就能靠报错差异
     * 一个个试出哪些账号是真实存在的（这叫「账号枚举」）。
     */
    public AdminLoginVO login(AdminLoginDTO dto) {
        // ① 查账号。trim() 去掉用户误输入的首尾空格
        Employee employee = employeeMapper.getByUsername(dto.getUsername().trim());
        if (employee == null) {
            throw new BusinessException("账号或密码错误");
        }

        // ② 校验密码：不是解密比对，而是把明文再算一遍哈希，比较结果
        if (!passwordEncoder.matches(dto.getPassword(), employee.getPassword())) {
            throw new BusinessException("账号或密码错误");
        }

        // ③ 校验状态：密码对了，但账号可能已被管理员停用
        if (employee.getStatus() != null && employee.getStatus() == 0) {
            throw new BusinessException("该账号已被禁用，请联系管理员");
        }

        // ④ 签发令牌。用管理端密钥签名，用户端接口验不过
        String token = jwtUtil.createAdminToken(employee.getId(), employee.getUsername(), employee.getName());
        return new AdminLoginVO(token, employee.getId(), employee.getUsername(), employee.getName(), employee.getRole());
    }

    /**
     * 根据 ID 查询员工信息。
     *
     * 业务判断：
     *   ① 按主键查不到员工 → 抛「员工不存在」业务异常，由全局异常处理器统一转成 Result.error；
     *   ② 查到后把密码哈希抹掉，避免跟着响应泄露出去。
     *
     * @param id 员工主键
     * @return 员工信息（密码字段已置空）
     */
    public Employee getById(Long id) {
        Employee e = employeeMapper.getById(id);
        if (e == null) {
            throw new BusinessException("员工不存在");
        }
        e.setPassword(null);
        return e;
    }

    /**
     * 带可选条件的员工列表。
     *
     * 两个参数都可以不传，四种组合交给 SQL 里的动态条件处理：
     *   name 为空        → 不拼姓名条件（全部）
     *   status 为 null   → 不拼状态条件（启用 + 禁用都查）
     *
     * 这里多做了一件小事：把空串 / 纯空格统一成 null。
     * 因为前端不填输入框时传的是 name=，到 controller 就是空字符串，
     * 不归一化的话 XML 里得同时判 null 和空串，判断逻辑会散落在 SQL 里。
     *
     * @param name   姓名关键字，可为空（模糊匹配）
     * @param status 状态 1 启用 / 0 禁用，可为 null
     * @return 员工列表（密码哈希已抹掉）
     */
    public List<Employee> list(String name, Integer status) {
        String keyword = StringUtils.hasText(name) ? name.trim() : null;
        List<Employee> employees = employeeMapper.list(keyword, status);
        // SQL 已经没查 password 了，这里再抹一次，防止以后有人改成 select *
        employees.forEach(e -> e.setPassword(null));
        return employees;
    }

    /**
     * 新增账号（管理端的「注册」）
     *
     * 三个关键动作：
     *   1. 查重 —— 应用层先挡一次
     *   2. encode —— 明文转哈希，绝不明文入库
     *   3. 兜底 —— 数据库唯一索引 uk_employee_username 挡住并发插入
     */
    public void save(Employee employee) {
        if (!StringUtils.hasText(employee.getUsername())) {
            throw new BusinessException("请输入登录账号");
        }
        if (!StringUtils.hasText(employee.getName())) {
            throw new BusinessException("请输入姓名");
        }
        if (employeeMapper.countByUsername(employee.getUsername().trim(), null) > 0) {
            throw new BusinessException("账号已存在，请更换");
        }

        // 没填密码就用默认密码
        String raw = StringUtils.hasText(employee.getPassword()) ? employee.getPassword() : DEFAULT_PASSWORD;

        employee.setUsername(employee.getUsername().trim());
        // ★ 核心：明文 → BCrypt 哈希。同一个密码每次 encode 结果都不同（因为盐随机）
        employee.setPassword(passwordEncoder.encode(raw));
        employee.setRole(StringUtils.hasText(employee.getRole()) ? employee.getRole() : "EMPLOYEE");
        employee.setStatus(employee.getStatus() == null ? 1 : employee.getStatus());

        employeeMapper.insert(employee);
    }

    /**
     * 修改密码
     *
     * 必须先验原密码，否则令牌被盗后攻击者可以直接改密占号。
     */
    public void changePassword(Long id, PasswordDTO dto) {
        Employee employee = employeeMapper.getById(id);
        if (employee == null) {
            throw new BusinessException("账号不存在");
        }
        if (!passwordEncoder.matches(dto.getOldPassword(), employee.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        if (dto.getNewPassword().length() < 6) {
            throw new BusinessException("新密码至少 6 位");
        }

        Employee update = new Employee();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        employeeMapper.update(update);
    }

    /**
     * 批量停用员工（PUT /admin/employees/disable，请求体是 id 数组）
     *
     * 停用 = 把 status 置 0，不是物理删除：
     *   ① 员工数据还要留着，方便日后追溯是谁操作过系统；
     *   ② 停用后该账号登录会被登录接口的第 ③ 道关卡拦住。
     *
     * 校验说明：
     *   ids 为空 → 直接报错。不校验的话 SQL 会拼出 where id in ()，属于语法错误，
     *              用户看到的会是 500 而不是一句能读懂的提示。
     *   顺手清掉 null 与重复 id，SUCCESS 提示里还能告诉前端实际停用了几个。
     *
     * @param ids 员工主键集合
     * @return 实际被停用的行数
     */
    public int batchDisable(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("请选择要停用的员工");
        }
        List<Long> targetIds = ids.stream()
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (targetIds.isEmpty()) {
            throw new BusinessException("请选择要停用的员工");
        }
        return employeeMapper.batchDisable(targetIds);
    }
}