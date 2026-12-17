package com.shiguang.takeout.mapper;

import com.shiguang.takeout.entity.Employee;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 员工账号数据访问
 *
 * MyBatis 的写法：接口只声明方法，SQL 写在 resources/mapper/EmployeeMapper.xml 里。
 * 两者的对应关系靠「namespace = 接口全限定名」+「id = 方法名」。
 *
 * @Param("username") 的作用：把参数以 username 这个名字传给 XML 里的 #{username}。
 * 单个参数时可以省略，多个参数时必须加，否则 XML 里只能用 param1/param2。
 */
public interface EmployeeMapper {

    /** 按登录账号查（登录的第一步） */
    Employee getByUsername(@Param("username") String username);

    /** 按 id 查（拿到令牌后查当前登录人信息） */
    Employee getById(@Param("id") Long id);

    /**
     * 带可选条件的员工列表
     *
     * name 和 status 都可能为 null —— 为 null 时 XML 里的 <if> 不会拼这一段条件，
     * 所以同一个方法能同时应付「查全部」「只按姓名」「只按状态」「姓名+状态」四种情况。
     */
    List<Employee> list(@Param("name") String name, @Param("status") Integer status);

    /** 新增账号，注册时把 BCrypt 哈希写进去 */
    int insert(Employee employee);

    /** 动态更新，只更新传了值的字段（改密码时只传 id + password） */
    int update(Employee employee);

    /** 统计同名账号数量，用于注册时的账号查重 */
    int countByUsername(@Param("username") String username, @Param("excludeId") Long excludeId);

    /**
     * 批量停用：把一批 id 的 status 统一置 0
     *
     * 参数是集合，所以必须加 @Param("ids")：
     * XML 里的 <foreach collection="ids"> 就是靠这个名字找到集合的。
     *
     * @param ids 员工主键集合（非空）
     * @return 实际更新的行数
     */
    int batchDisable(@Param("ids") List<Long> ids);
}