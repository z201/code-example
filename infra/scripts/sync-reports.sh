#!/usr/bin/env bash
# ╔═══════════════════════════════════════════════════════════════╗
# ║  sync-reports.sh — 远程运行时快照 + 测试报告拉取到本地         ║
# ╚═══════════════════════════════════════════════════════════════╝
#
# 用法：
#   # run-integration.sh 尾部自动调用（需要设置 SYNC_LOCAL=1）
#   SYNC_LOCAL=1 bash infra/scripts/run-integration.sh --module XXX
#
#   # 手动拉取某次运行（指定远程 run 目录 + 项目名）
#   bash infra/scripts/sync-reports.sh <remote-project-name> [reports-dir]
#   例: bash infra/scripts/sync-reports.sh example-test-1796566586
#   例: bash infra/scripts/sync-reports.sh example-test /home/workspace/reports/code-example
#
# 产出：本地 .workspace/runs/<timestamp>/
#   ├── final-compose.yaml   ← docker compose config 最终解析配置
#   ├── compose-ps.txt       ← 容器状态快照
#   ├── compose-logs.txt     ← 容器日志尾部（tail 200）
#   ├── compose-events.txt   ← 容器事件流
#   ├── failsafe-reports/    ← 测试报告（从远程 rsync 拉）
#   └── jacoco/              ← 覆盖率报告

set -euo pipefail

# ── 路径常量 ──
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
PROJECT_ROOT="$(cd "${SCRIPT_DIR}/../.." && pwd)"
LOCAL_WORKSPACE="${PROJECT_ROOT}/.workspace"
LOCAL_RUNS="${LOCAL_WORKSPACE}/runs"

# 远程连接参数（可被环境变量覆盖）
REMOTE_HOST="${REMOTE_HOST:-root@192.168.31.161}"
REMOTE_CODE_DIR="${REMOTE_CODE_DIR:-/home/workspace/code-example}"
REMOTE_REPORTS_ROOT="${REMOTE_REPORTS_ROOT:-/home/workspace/reports/code-example}"
REMOTE_RUN_DIR="/tmp/sync-reports"

# ── 参数解析 ──
PROJECT_NAME="${1:-${COMPOSE_PROJECT_NAME:-example-test}}"
REPORTS_DIR="${2:-${REMOTE_REPORTS_ROOT}}"
LOCAL_TS="$(date +%Y%m%d_%H%M%S)"
LOCAL_OUT="${LOCAL_RUNS}/${LOCAL_TS}"

echo "══════════════════════════════════════════════════════════════"
echo "📦 sync-reports.sh"
echo "══════════════════════════════════════════════════════════════"
echo "  远程主机: ${REMOTE_HOST}"
echo "  项目名:   ${PROJECT_NAME}"
echo "  远程报告: ${REPORTS_DIR}"
echo "  本地输出: ${LOCAL_OUT}"
echo ""

# ── 本地目录准备 ──
mkdir -p "${LOCAL_OUT}"

# ── SSH 远程采集运行时快照 ──
echo "▶ 采集远程运行时快照..."
ssh "${REMOTE_HOST}" "mkdir -p ${REMOTE_RUN_DIR}" 2>/dev/null || {
  echo "⚠️  SSH 连接失败，跳过运行时快照"
  echo "   本地只同步已有的报告目录（如果存在）"
}

# 采集 compose config（需要已知 compose 调用参数）
# 复用 run-integration.sh 的默认参数
ssh "${REMOTE_HOST}" "
  cd ${REMOTE_CODE_DIR}
  echo '--- docker compose config ---'
  docker compose --env-file infra/config/.env \
    -f infra/compose/base.yaml \
    -f infra/override/test.yaml \
    --profile all config > ${REMOTE_RUN_DIR}/final-compose.yaml 2>&1 || \
    echo '⚠️ compose config 失败' > ${REMOTE_RUN_DIR}/final-compose.yaml

  echo '--- docker compose ps ---'
  docker compose -p ${PROJECT_NAME} ps > ${REMOTE_RUN_DIR}/compose-ps.txt 2>&1 || true

  echo '--- docker compose logs ---'
  docker compose -p ${PROJECT_NAME} logs --tail=200 > ${REMOTE_RUN_DIR}/compose-logs.txt 2>&1 || true

  echo '--- docker compose events ---'
  timeout 1 docker compose -p ${PROJECT_NAME} events > ${REMOTE_RUN_DIR}/compose-events.txt 2>&1 || true

  echo '✅ 远程快照采集完成'
" 2>/dev/null || {
  echo "⚠️ 远程快照采集失败，跳过"
}

# ── SSH 采集测试报告目录列表 ──
LATEST_REPORT_DIR=$(ssh "${REMOTE_HOST}" "ls -td ${REPORTS_DIR}/*/ 2>/dev/null | head -1" 2>/dev/null || echo "")

if [ -n "${LATEST_REPORT_DIR}" ]; then
  echo ""
  echo "▶ 发现最新远程报告目录: ${LATEST_REPORT_DIR}"
  echo "   拉取到本地 ${LOCAL_OUT}/"

  # 优先 rsync（断点续传 + 压缩），fallback scp
  if command -v rsync &>/dev/null; then
    rsync -avz --progress "${REMOTE_HOST}:${LATEST_REPORT_DIR}" "${LOCAL_OUT}/" \
      2>/dev/null || \
      rsync -avz --progress -e "ssh -o StrictHostKeyChecking=no" \
        "${REMOTE_HOST}:${LATEST_REPORT_DIR}" "${LOCAL_OUT}/"
  else
    scp -r -o StrictHostKeyChecking=no "${REMOTE_HOST}:${LATEST_REPORT_DIR}" "${LOCAL_OUT}/" 2>/dev/null || true
  fi
  echo "✅ 测试报告拉取完成"
else
  echo ""
  echo "⚠️ 未找到远程报告目录（可能测试还没跑或路径不对）"
fi

# ── scp 拉取远程运行时快照 ──
echo ""
echo "▶ 拉取远程运行时快照..."
for f in final-compose.yaml compose-ps.txt compose-logs.txt compose-events.txt; do
  scp -o StrictHostKeyChecking=no "${REMOTE_HOST}:${REMOTE_RUN_DIR}/${f}" "${LOCAL_OUT}/" 2>/dev/null || true
done
echo "✅ 运行时快照拉取完成"

# ── 清理远程临时文件 ──
ssh "${REMOTE_HOST}" "rm -rf ${REMOTE_RUN_DIR}" 2>/dev/null || true

# ── 汇总 ──
echo ""
echo "══════════════════════════════════════════════════════════════"
echo "✅ sync-reports.sh 完成"
echo "══════════════════════════════════════════════════════════════"
echo ""
echo "📁 本地目录结构:"
ls -la "${LOCAL_OUT}" 2>/dev/null | tail -10
echo ""
echo "📂 完整路径: ${LOCAL_OUT}"
echo ""
echo "💡 下次跑 run-integration.sh 时设置 SYNC_LOCAL=1 自动拉取:"
echo "   SYNC_LOCAL=1 bash infra/scripts/run-integration.sh --module XXX"
