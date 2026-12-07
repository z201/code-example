#!/usr/bin/env bash
# ╔═══════════════════════════════════════════════════════════════════╗
# ║  clean-stacks.sh — 精准清理 code-example Docker 痕迹                 ║
# ║                                                                     ║
# ║  扫描远程/本地 Docker，只清理项目自己的前缀资源：                      ║
# ║    example-test-*    （run-integration.sh 临时栈，最多的残留）       ║
# ║    example-staging-* （准生产 compose 残留容器/volume）              ║
# ║                                                                     ║
# ║  安全机制：                                                          ║
# ║    ① 只按前缀匹配，不误伤其他业务容器                                 ║
# ║    ② 默认 --dry-run，预览确认后加 --yes 执行                         ║
# ║    ③ Compose down（最彻底）优先，fallback 到 docker rm -f             ║
# ║    ④ 跳过 bridge/host/none 系统网络 + Up 中的准生产容器               ║
# ║                                                                     ║
# ║  用法：                                                              ║
# ║    ./infra/scripts/clean-stacks.sh --dry-run          # 预览          ║
# ║    ./infra/scripts/clean-stacks.sh --yes              # 执行          ║
# ║    ./infra/scripts/clean-stacks.sh --yes --prefix example-test  # 只清某前缀 ║
# ║    ssh root@192.168.31.161 'bash -s' < clean-stacks.sh --yes        ║
# ╚═══════════════════════════════════════════════════════════════════╝

set -euo pipefail

# ── 参数解析 ──
DRY_RUN=true
YES=false
PREFIX="all"  # all | example-test | example-staging

while [ $# -gt 0 ]; do
  case "$1" in
    --dry-run) DRY_RUN=true ;;
    --yes)     DRY_RUN=false; YES=true ;;
    --prefix)  PREFIX="$2"; shift ;;
    -h|--help) cat "$0" | grep -E '^\s*# ║|^\s*# ╔|^\s*# ╚|^\s*# ──' | sed 's/^# //'; exit 0 ;;
    *) echo "未知参数: $1（支持 --dry-run / --yes / --prefix <name>）"; exit 1 ;;
  esac
  shift
done

# ── 前缀列表 ──
declare -a TARGET_PREFIXES
case "${PREFIX}" in
  example-test)   TARGET_PREFIXES=("example-test") ;;
  example-staging) TARGET_PREFIXES=("example-staging") ;;
  *)              TARGET_PREFIXES=("example-test" "example-staging") ;;
esac

# ── 颜色 ──
RED='\033[0;31m'; YELLOW='\033[1;33m'; GREEN='\033[0;32m'; CYAN='\033[0;36m'; NC='\033[0m'

echo "═══════════════════════════════════════════════════════════════════"
echo "  🧹  code-example Docker 痕迹清理"
echo "  模式:  $( ${DRY_RUN} && echo -e "${YELLOW}--dry-run 预览${NC}" || echo -e "${RED}--yes 执行${NC}")"
echo "  前缀:  ${TARGET_PREFIXES[*]}"
echo "═══════════════════════════════════════════════════════════════════"

# ── helper: 在列表中找前缀匹配 ──
match_prefix() {
  local name="$1"
  for p in "${TARGET_PREFIXES[@]}"; do
    if [[ "${name}" == "${p}"* ]]; then
      return 0
    fi
  done
  return 1
}

# ════════════════════════════════════════════════════════════════════
# Step 1: 扫描并分类
# ════════════════════════════════════════════════════════════════════

echo ""
echo "▶ Step 1: 扫描痕迹"

declare -a RM_CONTAINERS=()
declare -a RM_NETWORKS=()
declare -a RM_VOLUMES=()

# 1a. 容器（含停止的）
ALL_CONTAINERS=$(docker ps -a --format '{{.Names}} {{.Status}}' 2>/dev/null || true)
while IFS= read -r line; do
  [ -z "${line}" ] && continue
  cname="${line%% *}"
  cstatus="${line#* }"
  if match_prefix "${cname}"; then
    # 准生产 Up 中的容器跳过（安全兜底）
    if [[ "${cstatus}" == Up* ]] && [[ "${cname}" == example-staging* ]]; then
      echo "   ⚠️  跳过 Up 状态准生产容器: ${cname} (${cstatus})"
      continue
    fi
    RM_CONTAINERS+=("${cname}")
  fi
done <<< "${ALL_CONTAINERS}"

# 1b. 网络（跳过 bridge/host/none 系统网络）
ALL_NETWORKS=$(docker network ls --format '{{.Name}}' 2>/dev/null || true)
while IFS= read -r nname; do
  [ -z "${nname}" ] && continue
  case "${nname}" in
    bridge|host|none) continue ;;
  esac
  if match_prefix "${nname}"; then
    RM_NETWORKS+=("${nname}")
  fi
done <<< "${ALL_NETWORKS}"

# 1c. Volume
ALL_VOLUMES=$(docker volume ls --format '{{.Name}}' 2>/dev/null || true)
while IFS= read -r vname; do
  [ -z "${vname}" ] && continue
  if match_prefix "${vname}"; then
    RM_VOLUMES+=("${vname}")
  fi
done <<< "${ALL_VOLUMES}"

# ── 打印清单 ──
echo ""
echo "  ┌───────────────────────────────────────────────────────────"
echo "  │ 容器 (${#RM_CONTAINERS[@]})"
for c in "${RM_CONTAINERS[@]:-}"; do [ -n "${c}" ] && echo "  │  📦 ${c}"; done
echo "  │ 网络 (${#RM_NETWORKS[@]})"
for n in "${RM_NETWORKS[@]:-}"; do [ -n "${n}" ] && echo "  │  🌐 ${n}"; done
echo "  │ Volume (${#RM_VOLUMES[@]})"
for v in "${RM_VOLUMES[@]:-}"; do [ -n "${v}" ] && echo "  │  💾 ${v}"; done
echo "  └───────────────────────────────────────────────────────────"

TOTAL=$(( ${#RM_CONTAINERS[@]} + ${#RM_NETWORKS[@]} + ${#RM_VOLUMES[@]} ))
if [ "${TOTAL}" -eq 0 ]; then
  echo ""
  echo -e "${GREEN}✅ 零痕迹，无需清理${NC}"
  exit 0
fi

# ── dry-run 到此结束 ──
if ${DRY_RUN}; then
  echo ""
  echo -e "${YELLOW}☝️  预览完成。加 --yes 执行：${NC}"
  echo "    $0 --yes"
  exit 0
fi

# ════════════════════════════════════════════════════════════════════
# Step 2: 执行清理（容器 → 网络 → Volume，严格顺序）
# ════════════════════════════════════════════════════════════════════

echo ""
echo "▶ Step 2: 执行清理"
echo ""

# 2a. 先尝试 docker compose down（如果能找到 compose 文件）
#     比 docker rm -f 更彻底，同时清理网络和 volume
WORKDIR="${PROJECT_ROOT:-$(cd "$(dirname "$0")/../.." && pwd)}"
COMPOSE_FILES="--env-file ${WORKDIR}/config/.env -f ${WORKDIR}/compose/base.yaml"

for prefix in "${TARGET_PREFIXES[@]}"; do
  # 从容器名推断 project name 前缀（example-test-1796681276 → example-test-%）
  PROJECT_PREFIX="${prefix}"
  EXISTING_PROJECTS=$(docker ps -a --format '{{.Names}}' 2>/dev/null \
    | grep -E "^${PROJECT_PREFIX}-[0-9]+" \
    | sed 's/\(-mysql-[0-9]\|-redis-[0-9]\|-postgres-[0-9]\|-zookeeper-[0-9]\|-run-[0-9]\)$//' \
    | sort -u || true)

  for proj in ${EXISTING_PROJECTS}; do
    echo -e "  ${CYAN}⏳ docker compose down -v -p ${proj}${NC}"
    docker compose ${COMPOSE_FILES} -p "${proj}" down -v 2>&1 | tail -3 || true
  done

  # example-staging 也尝试 compose down
  if [ "${prefix}" == "example-staging" ]; then
    if [ -f "${WORKDIR}/override/staging.yaml" ]; then
      echo -e "  ${CYAN}⏳ docker compose down -v -p example-staging${NC}"
      docker compose ${COMPOSE_FILES} -f "${WORKDIR}/override/staging.yaml" \
        -p example-staging down -v 2>&1 | tail -3 || true
    fi
  fi
done

# 2b. Fallback: docker rm -f 残留容器（compose down 可能因文件缺失而 skip）
REMAINING=()
for c in "${RM_CONTAINERS[@]}"; do
  if docker inspect "${c}" >/dev/null 2>&1; then
    REMAINING+=("${c}")
  fi
done

if [ ${#REMAINING[@]} -gt 0 ]; then
  echo ""
  echo "  🧨 Fallback: docker rm -f ${#REMAINING[@]} 个残留容器"
  docker rm -f "${REMAINING[@]}" 2>&1 | tail -5 || true
fi

# 2c. 网络（容器清完才能删网络）
if [ ${#RM_NETWORKS[@]} -gt 0 ]; then
  echo ""
  echo "  🌐 删除 ${#RM_NETWORKS[@]} 个网络"
  for n in "${RM_NETWORKS[@]}"; do
    docker network rm "${n}" 2>&1 | grep -v "not found" || true
  done
fi

# 2d. Volume（最后删，可能被容器占用）
if [ ${#RM_VOLUMES[@]} -gt 0 ]; then
  echo ""
  echo "  💾 删除 ${#RM_VOLUMES[@]} 个 Volume"
  for v in "${RM_VOLUMES[@]}"; do
    docker volume rm "${v}" 2>&1 | grep -v "not found\|volume is in use" || true
  done
fi

# ════════════════════════════════════════════════════════════════════
# Step 3: 验证
# ════════════════════════════════════════════════════════════════════

echo ""
echo "▶ Step 3: 验证"

LEFT_CONTAINERS=0; LEFT_NETWORKS=0; LEFT_VOLUMES=0

ALL_CONTAINERS2=$(docker ps -a --format '{{.Names}}' 2>/dev/null || true)
while IFS= read -r c; do
  match_prefix "${c}" && LEFT_CONTAINERS=$((LEFT_CONTAINERS + 1))
done <<< "${ALL_CONTAINERS2}"

ALL_NETWORKS2=$(docker network ls --format '{{.Name}}' 2>/dev/null || true)
while IFS= read -r n; do
  match_prefix "${n}" && LEFT_NETWORKS=$((LEFT_NETWORKS + 1))
done <<< "${ALL_NETWORKS2}"

ALL_VOLUMES2=$(docker volume ls --format '{{.Name}}' 2>/dev/null || true)
while IFS= read -r v; do
  match_prefix "${v}" && LEFT_VOLUMES=$((LEFT_VOLUMES + 1))
done <<< "${ALL_VOLUMES2}"

echo ""
echo "  ┌───────────────────────────────────────────────────────────"
echo "  │ 容器: ${GREEN}${#RM_CONTAINERS[@]} → ${LEFT_CONTAINERS}${NC}"
echo "  │ 网络: ${GREEN}${#RM_NETWORKS[@]} → ${LEFT_NETWORKS}${NC}"
echo "  │ Vol:  ${GREEN}${#RM_VOLUMES[@]} → ${LEFT_VOLUMES}${NC}"
echo "  └───────────────────────────────────────────────────────────"

if [ $((LEFT_CONTAINERS + LEFT_NETWORKS + LEFT_VOLUMES)) -eq 0 ]; then
  echo ""
  echo -e "  ${GREEN}🎉 全部清理完成，零痕迹${NC}"
else
  echo ""
  echo -e "  ${YELLOW}⚠️  仍有残留（可能是 Up 中的容器或被其他容器引用）${NC}"
  echo "     重新执行脚本或手动检查："
  echo "     docker ps -a | grep example-"
fi

# ── 清理悬空镜像（独立前缀检查） ──
DANGLING=$(docker images -q -f dangling=true 2>/dev/null || true)
if [ -n "${DANGLING}" ]; then
  DANGLING_CNT=$(echo "${DANGLING}" | wc -l | xargs)
  echo ""
  echo "  🔍 发现 ${DANGLING_CNT} 个悬空镜像"
  if ${YES}; then
    docker image prune -f 2>&1 | tail -3
    echo "  ✅ 悬空镜像已清理"
  else
    echo "     (加 --yes 一并清理)"
  fi
fi

echo ""
echo "═══════════════════════════════════════════════════════════════════"
echo "  完成"
echo "═══════════════════════════════════════════════════════════════════"
