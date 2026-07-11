const initialMenus = [
  { id: "menu-1", parentId: null, label: "홈" },
  { id: "menu-2", parentId: null, label: "상품" },
  { id: "menu-3", parentId: "menu-2", label: "상의" },
  { id: "menu-4", parentId: "menu-2", label: "하의" },
  { id: "menu-5", parentId: "menu-3", label: "니트" },
  { id: "menu-6", parentId: null, label: "고객센터" },
  { id: "menu-7", parentId: "menu-6", label: "FAQ" },
];

const state = {
  menus: structuredClone(initialMenus),
  renderMode: "tree",
  dataView: "flat",
};

const els = {
  form: document.querySelector("#menuForm"),
  labelInput: document.querySelector("#menuLabel"),
  parentSelect: document.querySelector("#parentSelect"),
  flatList: document.querySelector("#flatList"),
  menuPreview: document.querySelector("#menuPreview"),
  itemCount: document.querySelector("#itemCount"),
  dataOutput: document.querySelector("#dataOutput"),
  resetMenu: document.querySelector("#resetMenu"),
  copyJson: document.querySelector("#copyJson"),
  renderModeLabel: document.querySelector("#renderModeLabel"),
  menuItemTemplate: document.querySelector("#menuItemTemplate"),
  modeTabs: document.querySelectorAll("[data-mode]"),
  dataTabs: document.querySelectorAll("[data-data-view]"),
};

function createId() {
  return `menu-${crypto.randomUUID().slice(0, 8)}`;
}

function getDepth(menu, menus) {
  let depth = 1;
  let parentId = menu.parentId;

  while (parentId) {
    const parent = menus.find((item) => item.id === parentId);
    if (!parent) break;

    depth += 1;
    parentId = parent.parentId;
  }

  return depth;
}

function withDepth(menus) {
  return menus.map((menu) => ({
    ...menu,
    depth: getDepth(menu, menus),
  }));
}

function buildMenuTree(menus) {
  const nodeMap = new Map();
  const roots = [];

  menus.forEach((menu) => {
    nodeMap.set(menu.id, {
      ...menu,
      depth: getDepth(menu, menus),
      children: [],
    });
  });

  nodeMap.forEach((node) => {
    if (!node.parentId) {
      roots.push(node);
      return;
    }

    const parent = nodeMap.get(node.parentId);
    if (parent) {
      parent.children.push(node);
    } else {
      roots.push(node);
    }
  });

  return roots;
}

function collectChildrenIds(parentId, menus) {
  const directChildren = menus.filter((menu) => menu.parentId === parentId);
  return directChildren.flatMap((child) => [
    child.id,
    ...collectChildrenIds(child.id, menus),
  ]);
}

function renderParentOptions() {
  const menusWithDepth = withDepth(state.menus);

  els.parentSelect.replaceChildren(
    new Option("없음: 최상위 메뉴", ""),
    ...menusWithDepth.map((menu) => {
      const prefix = "· ".repeat(menu.depth - 1);
      return new Option(`${prefix}${menu.label}`, menu.id);
    }),
  );
}

function renderFlatList() {
  const menusWithDepth = withDepth(state.menus);
  els.itemCount.textContent = `${menusWithDepth.length} items`;

  const items = menusWithDepth.map((menu) => {
    const item = document.createElement("li");
    item.className = "flat-item";

    const content = document.createElement("div");
    const title = document.createElement("strong");
    title.textContent = menu.label;

    const meta = document.createElement("div");
    meta.className = "flat-meta";
    meta.textContent = `id: ${menu.id} / parentId: ${menu.parentId ?? "null"}`;

    const depth = document.createElement("span");
    depth.className = "depth-chip";
    depth.textContent = `depth ${menu.depth}`;

    const remove = document.createElement("button");
    remove.className = "remove-button";
    remove.type = "button";
    remove.title = `${menu.label} 삭제`;
    remove.setAttribute("aria-label", `${menu.label} 삭제`);
    remove.textContent = "×";
    remove.addEventListener("click", () => removeMenu(menu.id));

    content.append(title, meta);
    item.append(content, depth, remove);
    return item;
  });

  els.flatList.replaceChildren(...items);
}

function renderMenuNode(node) {
  const fragment = els.menuItemTemplate.content.cloneNode(true);
  const li = fragment.querySelector(".menu-node");
  const row = fragment.querySelector(".menu-row");
  const chevron = fragment.querySelector(".menu-chevron");
  const name = fragment.querySelector(".menu-name");
  const depth = fragment.querySelector(".menu-depth");
  const children = fragment.querySelector(".menu-children");

  row.style.marginLeft = state.renderMode === "flat" ? `${(node.depth - 1) * 18}px` : "0";
  name.textContent = node.label;
  depth.textContent = `D${node.depth}`;

  if (node.children.length === 0) {
    chevron.classList.add("is-empty");
  }

  children.replaceChildren(...node.children.map(renderMenuNode));
  li.dataset.id = node.id;

  return fragment;
}

function renderPreview() {
  const tree = buildMenuTree(state.menus);
  const rootList = document.createElement("ul");
  rootList.replaceChildren(...tree.map(renderMenuNode));

  els.menuPreview.dataset.view = state.renderMode;
  els.menuPreview.replaceChildren(rootList);
  els.renderModeLabel.textContent =
    state.renderMode === "tree" ? "children 재귀 렌더링" : "depth 들여쓰기 렌더링";
}

function getTraceText() {
  const tree = buildMenuTree(state.menus);
  const lines = [];

  function walk(nodes, parentLabel = "ROOT") {
    nodes.forEach((node) => {
      lines.push(
        `${"  ".repeat(node.depth - 1)}render("${node.label}") // parent: ${parentLabel}, depth: ${node.depth}`,
      );
      walk(node.children, node.label);
    });
  }

  walk(tree);
  return lines.join("\n");
}

function renderDataOutput() {
  const dataByView = {
    flat: withDepth(state.menus),
    tree: buildMenuTree(state.menus),
    trace: getTraceText(),
  };

  els.dataOutput.textContent =
    state.dataView === "trace"
      ? dataByView.trace
      : JSON.stringify(dataByView[state.dataView], null, 2);
}

function renderTabs() {
  els.modeTabs.forEach((button) => {
    button.classList.toggle("is-active", button.dataset.mode === state.renderMode);
  });

  els.dataTabs.forEach((button) => {
    button.classList.toggle("is-active", button.dataset.dataView === state.dataView);
  });
}

function render() {
  renderParentOptions();
  renderFlatList();
  renderPreview();
  renderDataOutput();
  renderTabs();
}

function addMenu(label, parentId) {
  state.menus = [
    ...state.menus,
    {
      id: createId(),
      parentId: parentId || null,
      label,
    },
  ];
  render();
}

function removeMenu(id) {
  const childIds = collectChildrenIds(id, state.menus);
  const idsToRemove = new Set([id, ...childIds]);
  state.menus = state.menus.filter((menu) => !idsToRemove.has(menu.id));
  render();
}

els.form.addEventListener("submit", (event) => {
  event.preventDefault();

  const formData = new FormData(event.currentTarget);
  const label = formData.get("label").trim();
  const parentId = formData.get("parentId");

  if (!label) return;

  addMenu(label, parentId);
  els.labelInput.value = "";
  els.labelInput.focus();
});

els.resetMenu.addEventListener("click", () => {
  state.menus = structuredClone(initialMenus);
  render();
});

els.copyJson.addEventListener("click", async () => {
  await navigator.clipboard.writeText(els.dataOutput.textContent);
  els.copyJson.textContent = "✓";
  window.setTimeout(() => {
    els.copyJson.textContent = "⧉";
  }, 900);
});

els.modeTabs.forEach((button) => {
  button.addEventListener("click", () => {
    state.renderMode = button.dataset.mode;
    render();
  });
});

els.dataTabs.forEach((button) => {
  button.addEventListener("click", () => {
    state.dataView = button.dataset.dataView;
    render();
  });
});

render();
