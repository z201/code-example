#!/usr/bin/env bash
#
# cleanup-reports.sh — 清理历史集成测试报告
#
# 默认保留 7 天以内的报告，超过的删除
# 清理范围：target/failsafe-reports/ + target/site/jacoco/
#
# 用法：
#   ./test-env/scripts/cleanup-reports.sh          默认 7 天保留
#   ./test-env/scripts/cleanup-reports.sh 30        保留 30 天
#   ./test-env/scripts/cleanup-reports.sh --dry-run 预览不删除
#   ./test-env/scripts/cleanup-reports.sh --all      删除所有

set -euo pipefail

KEEP_DAYS=7
DRY_RUN=false
CLEAN_ALL=false

while [ $# -gt 0 ]; do
  case "$1" in
    --dry-run) DRY_RUN=true; shift ;;
    --all) CLEAN_ALL=true; shift ;;
    -h|--help)
      cat <<EOF
用法: $(basename "$0") [选项] [保留天数]

选项:
  --dry-run          只预览将删除的文件，不实际删除
  --all              删除所有报告文件（不按天数过滤）
  -h, --help         显示帮助

示例:
  $(basename "$0")                   清理 7 天前的报告
  $(basename "$0") 30                清理 30 天前的报告
  $(basename "$0") --dry-run 30      预览将删除哪些（保留 30 天）
  $(basename "$0") --all             删除所有报告
EOF
      exit 0 ;;
    *) KEEP_DAYS="$1"; shift ;;
  esac
done

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
PROJECT_ROOT=$(cd "${SCRIPT_DIR}/../.." && pwd)

echo "═══════════════════════════════════════════════════════════════════"
echo "  🧹  code-example 测试报告清理"
echo "═══════════════════════════════════════════════════════════════════"
echo "  项目根: ${PROJECT_ROOT}"
if ${DRY_RUN}; then echo "  模式:   🔎 预览（不实际删除）"; fi
if ${CLEAN_ALL}; then echo "  模式:   🔥 --all 不保留"; else echo "  保留:   ${KEEP_DAYS} 天以内"; fi
echo ""

REPORT_DIRS=(
  "${PROJECT_ROOT}/target/failsafe-reports"
  "${PROJECT_ROOT}/target/surefire-reports"
  "${PROJECT_ROOT}/target/site/jacoco"
)

declare -i TOTAL_FILES=0

for dir in "${REPORT_DIRS[@]}"; do
  RELATIVE_PATH=$(echo "${dir}" | sed "s|^${PROJECT_ROOT}/||")

  echo "📂  ${RELATIVE_PATH}/"

  if [ ! -d "${dir}" ]; then
    echo "     (目录不存在，跳过)"
    continue
  fi

  if ${CLEAN_ALL}; then
    FILES=$(find "${dir}" -type f 2>/dev/null || true)
  else
    FILES=$(find "${dir}" -type f -mtime +${KEEP_DAYS} 2>/dev/null || true)
  fi

  if [ -z "${FILES}" ]; then
    echo "     ✅ 无匹配文件"
    continue
  fi

  COUNT=$(echo "${FILES}" | wc -l)
  TOTAL_FILES=$((TOTAL_FILES + COUNT))

  if ${DRY_RUN}; then
    echo "     🔎  [预览] 将删除 ${COUNT} 个文件："
    echo "${FILES}" | head -10 | sed 's/^/        - /'
    [ "${COUNT}" -gt 10 ] && echo "        ... 等 ${COUNT} 个"
  else
    echo "     🗑️  正在删除 ${COUNT} 个文件..."
    echo "${FILES}" | while read -r f; do
      rm -f "${f}" 2>/dev/null && echo "        ✅ $(basename "${f}")" || echo "        ⚠️  失败 $(basename "${f}")"
    done
  fi
done

echo ""
echo "═══════════════════════════════════════════════════════════════════"
if ${DRY_RUN}; then
  echo "  🔎  预览完成，${TOTAL_FILES} 个文件将被删除"
  echo "      去掉 --dry-run 即可实际执行"
elif ${CLEAN_ALL}; then
  echo "  ✅  清理完成（--all），删除 ${TOTAL_FILES} 个文件"
else
  echo "  ✅  清理完成，删除 ${TOTAL_FILES} 个文件（保留 ${KEEP_DAYS} 天）"
fi
echo "═══════════════════════════════════════════════════════════════════"
