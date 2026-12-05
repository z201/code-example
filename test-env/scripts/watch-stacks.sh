#!/usr/bin/env bash
#
# watch-stacks.sh — 实时监控 code-example 测试栈队列和生命周期
#
# 只显示 example-test-* 前缀的栈，准生产 mysql/redis/zk/skywalking 等一律排除
# 纯 shell + docker compose + watch，零额外依赖
#
# 用法：
#   ./test-env/scripts/watch-stacks.sh          默认 2 秒刷新
#   ./test-env/scripts/watch-stacks.sh 5        5 秒刷新
#   CTRL+C 退出

set -uo pipefail

PREFIX="example-test"
INTERVAL=${1:-2}
PROJECT_ROOT=$(cd "$(dirname "$0")/../.." && pwd)
COMPOSE_FILE="${PROJECT_ROOT}/test-env/compose/base.yaml"

WATCH_CMD="
clear
echo '═══════════════════════════════════════════════════════════════════════'
echo '  🐳  code-example 集成测试栈队列  (watch ${INTERVAL}s, CTRL+C 退出)'
echo '  🔒  过滤: ${PREFIX}-* (准生产容器不显示)'
echo '═══════════════════════════════════════════════════════════════════════'
echo ''

echo '📦 活跃测试栈:'
docker compose -f ${COMPOSE_FILE} ls 2>/dev/null \
  | grep '${PREFIX}' \
  | sed 's/Running/\x1b[32mRunning\x1b[0m/g' \
  | sed 's/Stopped/\x1b[31mStopped\x1b[0m/g'
if ! docker compose -f ${COMPOSE_FILE} ls 2>/dev/null | grep -q '${PREFIX}'; then
  echo '   (空)'
fi

echo ''
echo '🔍 容器生命周期 (按 Stack 分组):'
docker ps --format 'table {{.Names}}\t{{.Status}}' 2>/dev/null \
  | grep '${PREFIX}' \
  | sed 's/Up .*/\x1b[32m& \x1b[0m/g' \
  | sed 's/Removing.*/\x1b[33m& \x1b[0m/g' \
  | sed 's/Exited.*/\x1b[31m& \x1b[0m/g'
if ! docker ps 2>/dev/null | grep -q '${PREFIX}'; then
  echo '   (空)'
fi

echo ''
echo '🗑️  残留测试栈:'
docker compose -f ${COMPOSE_FILE} ls -a 2>/dev/null \
  | grep '${PREFIX}' \
  | grep -v Running \
  | sed 's/.*/\x1b[90m& \x1b[0m/g'
if ! docker compose -f ${COMPOSE_FILE} ls -a 2>/dev/null | grep '${PREFIX}' | grep -qv Running; then
  echo '   ✅ 无残留'
fi

echo ''
echo '💡  清理残留: PROJECT_NAME=<栈名> ./test-env/scripts/run-integration.sh cleanup'
echo '📜  查看日志: PROJECT_NAME=<栈名> docker compose logs -f test-runner'
echo '🧹  清理报告: ./test-env/scripts/cleanup-reports.sh'
echo '═══════════════════════════════════════════════════════════════════════'
"

echo "启动实时监控 (${INTERVAL}s 刷新, CTRL+C 退出)..."
watch -n ${INTERVAL} --no-title "${WATCH_CMD}"
echo "✅ watch 已退出"
