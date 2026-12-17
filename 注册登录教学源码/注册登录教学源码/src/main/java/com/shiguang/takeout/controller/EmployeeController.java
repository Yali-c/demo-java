package com.shiguang.takeout.controller;

import com.shiguang.takeout.common.Result;
import com.shiguang.takeout.entity.Employee;
import com.shiguang.takeout.service.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端账号创建接口
 *
 * 这就是管理端的「注册」入口：由已登录的管理员在后台新增一个员工账号。
 * 和用户端的自助注册不同 —— 管理端不允许自己注册自己，
 * 只能由已有管理员开通，这是权限上的基本要求。
 *
 * 这个接口需要令牌（不在 excludePathPatterns 里），
 * 所以它也顺带演示了「带令牌才能调用受保护接口」。
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    /**
     * 新增员工账号
     *
     * 请求体示例：
     * {
     *   "username": "wangwu",
     *   "password": "123456",
     *   "name": "王五",
     *   "phone": "13800000002",
     *   "role": "EMPLOYEE"
     * }
     */
    @PostMapping("/employee")
    public Result<Void> save(@RequestBody Employee employee) {
        employeeService.save(employee);
        return Result.success("账号创建成功", null);
    }

    /**
     * 带可选条件的员工列表
     *
     * 请求示例：
     *   GET /admin/employees?name=&status=          四种组合都能查
     *   GET /admin/employees?name=王&status=1
     *
     * 四种组合：
     *   ① 都不传             → 全部员工
     *   ② 只传 name          → 姓名模糊匹配
     *   ③ 只传 status        → 状态精确匹配（1 启用 / 0 禁用）
     *   ④ name 和 status 都传 → 两个条件同时生效
     *
     * @RequestParam(required = false) 是关键：
     * 不加它，Spring 就把这两个参数当必填，前端不传直接 400；
     * 加了它，参数缺省时拿到 null，拼不拼这段 SQL 交给 XML 里的 <if> 决定。
     *
     * @param name   姓名关键字，可不传
     * @param status 状态，可不传（注意 0 是合法值，不能拿它当「没传」）
     * @return 员工列表（password 已抹掉）
     */
    @GetMapping("/employees")
    public Result<List<Employee>> list(@RequestParam(required = false) String name,
                                       @RequestParam(required = false) Integer status) {
        List<Employee> employees = employeeService.list(name, status);
        return Result.success("查询成功", employees);
    }

    /**
     * 根据 ID 查询当前员工信息
     *
     * 处理流程：
     *   1. 接收路径参数 id（员工主键）；
     *   2. 调 service 按 ID 查询员工；查不到会抛「员工不存在」业务异常，
     *      由 GlobalExceptionHandler 统一捕获并转成 Result.error；
     *   3. 查到后统一用 Result 封装返回，密码哈希已在 service 层抹掉。
     *
     * @param id 员工主键
     * @return 员工信息（返回前密码哈希已抹掉）
     */
    @GetMapping("/employee/{id}")
    public Result<Employee> getById(@PathVariable Long id) {
        Employee employee = employeeService.getById(id);
        return Result.success("查询成功", employee);
    }

    /**
     * 批量停用员工
     *
     * 请求示例：
     *   PUT /admin/employees/disable
     *   Content-Type: application/json
     *   Authorization: Bearer {{adminToken}}
     *
     *   [1, 2, 3]
     *
     * 几个说明：
     *   ① 用 PUT 而不是 POST —— 停用是「改状态」，幂等：同一批 id 停用两次，结果一样，
     *      这和 PUT 的语义天然吻合；
     *   ② 请求体直接是 JSON 数组 [1,2,3]，不是 {"ids":[...]}。
     *      所以 @RequestBody 直接接 List<Long>，Spring 用 Jackson 反序列化时认的就是数组本身；
     *      ★ 前端如果传 {"ids":[1,2,3]}，这里会 400 报反序列化失败 —— 报文形状必须对齐；
     *   ③ 路径写 /employees/disable 而 /admin/employee/{id} 用的是单数，
     *      这是沿用现有路由的风格，两者不冲突（/employee/{id} 的 id 只吃数字）。
     *
     * @param ids 员工主键数组，不能为空（空数组由 service 抛业务异常）
     * @return 统一结果，msg 里带上实际停用的人数
     */
    @PutMapping("/employees/disable")
    public Result<Void> batchDisable(@RequestBody List<Long> ids) {
        int rows = employeeService.batchDisable(ids);
        return Result.success("已停用 " + rows + " 个账号", null);
    }
}
