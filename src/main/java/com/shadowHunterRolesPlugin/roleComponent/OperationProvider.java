package com.shadowHunterRolesPlugin.roleComponent;

/**
 * 组件外部操作面，允许指令系统按玩家与组件 id 读写组件状态。
 * <p>payload 首词通常为操作动词，具体参数格式由实现组件定义。
 */
public interface OperationProvider {

    /** 处理整段操作指令，未识别或拒绝时返回 null，无回值时返回空串，否则返回结果文本。 */
    String onOperationCommand(String payload);
}
