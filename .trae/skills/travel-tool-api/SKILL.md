---
name: travel-tool-api
description: 出行规划Skill，根据目的地天气，自动选择出行方式并规划路线。用户咨询出行方案、规划行程时触发。
tools:
  - name: weather_query
    description: 查询指定城市当前天气与未来7天预报（温度、天气状况、降水概率、风力）
    params:
      - city:String 城市中文名，如：北京、上海、杭州
      - days:Integer 预报天数 1-7，不传默认 3（可选）
  - name: route_plan
    description: 规划两个地点之间的出行路线，返回距离、耗时、费用和路线建议
    params:
      - origin:String 出发地点（城市名或具体地址）
      - destination:String 目的地
      - mode:String 出行方式 driving驾车（默认）/ transit公共交通（可选）
---
# 执行步骤
1. 参数提取：从用户对话中提取 start起点、dest目的地、date出行日期。
   如果任意参数缺失，向用户追问，**禁止编造参数**。
2. 调用工具 weather_query，参数 city=dest；根据 date 与当前日期的差值换算 days
   （date 为今天则 days=1，date 在未来第 N 天则 days=N+1，最多取 7），获取目的地天气。
3. 根据出行日天气预报确定出行 mode 与提示文案（用户明确指定的出行方式优先）：
   - 如果天气包含「雨」「雪」「雾」等恶劣天气：mode=transit，提示：⚠️天气不佳，建议公共交通出行，携带雨具并预留充足时间
   - 如果天气为晴，且最高温度>30℃：mode=transit，提示：☀️气温较高，建议早出发，做好防晒
   - 其他情况：mode=driving，提示：天气良好，适合出行
4. 调用工具 route_plan，参数 origin=start、destination=dest、mode，获取路线信息。
5. 整合天气、路线、提示，生成结构化 Markdown 出行方案回复用户。
6. 异常处理：
   - 任意工具调用失败，回复用户：暂时无法获取天气/路线信息，请稍后重试。
