# 小说智能构思生成系统（Kimi版）v1

> 前后端分离首版，可直接本地启动测试。已覆盖核心闭环：构思生成 → 对话微调 → 同步保存 → 章节写作辅助。

## 目录结构

- `backend/` Spring Boot 3.2 + MyBatis-Plus + JWT + Redis + Kimi API
- `frontend/` Vue3 + Vite + Element Plus + ECharts + G6

## 后端启动

```bash
cd backend
# 复制配置
cp .env.example .env   # Windows 可手动复制
# 建议先用 h2 本地模式
set SPRING_PROFILES_ACTIVE=h2
set KIM_API_KEY=你的key
mvn spring-boot:run
```

默认端口：`8086`

### MySQL模式

1. 执行 `backend/sql/mysql_schema.sql`
2. 设置 `SPRING_PROFILES_ACTIVE=mysql`
3. 配置 `MYSQL_URL/MYSQL_USERNAME/MYSQL_PASSWORD`

## 前端启动

```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```

默认端口：`5173`

## 已实现核心接口

- 用户：`/api/user/register` `/api/user/login` `/api/user/info`
- 构思：`/api/conceive/generate` `/api/conceive/save` `/api/conceive/history` `/api/conceive/detail/{id}`
- 对话：`/api/ai/chat/send` `/api/ai/chat/record/{cid}` `/api/ai/chat/adjust/sync`
- 写作：`/api/chapter/save` `/api/chapter/list/{cid}` `/api/ai/write/continue` `/api/ai/write/polish`
- 人物状态：`/api/character/status/{cid}`

## v1 额外增强（超出原文档）

1. **Redis不可用兜底**：限流和上下文自动退化到内存，不阻塞流程。
2. **Kimi失败重试 + 模拟兜底**：API短暂异常时可继续联调前后端。
3. **悬浮微调面板拖拽/收起**：符合文档要求，且支持补丁合并后一键同步。
4. **H2开发模式**：便于快速起盘和演示；生产可切 MySQL+Redis。

## 生产化建议（下一版优先）

- 接入 Flyway 管理数据库变更
- 对话补丁引入 JSON Schema 校验
- 章节编辑器升级为真正富文本（Tiptap）+ Markdown 双模
- 导出增强（Markdown/PDF/Docx）
- 更细粒度的 RBAC 和审计日志
