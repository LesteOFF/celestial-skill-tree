(() => {
  const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
  const KIND = ["root", "minor", "major", "notable", "keystone", "portal", "legendary", "star"];
  const SIZE = [150, 74, 92, 104, 138, 132, 200, 200];
  const DOT = [9, 3, 4, 5, 8, 7, 11, 15];
  const GOLD = "#f3d15c";

  function bezier(x1, y1, x2, y2) {
    const curve = (t, a, b) => 3 * a * t * (1 - t) ** 2 + 3 * b * t * t * (1 - t) + t ** 3;
    return progress => {
      let low = 0;
      let high = 1;
      for (let step = 0; step < 18; step++) {
        const middle = (low + high) / 2;
        if (curve(middle, x1, x2) < progress) low = middle;
        else high = middle;
      }
      return curve((low + high) / 2, y1, y2);
    };
  }

  const picoSoft = bezier(0.695, 0, 0.29, 1);
  const longBrake = bezier(0.35, 0, 0, 1);
  const overshoot = bezier(0.34, 1.56, 0.64, 1);
  const clamp = (value, low, high) => Math.min(high, Math.max(low, value));

  function sharpen(canvas) {
    const ratio = Math.min(2, devicePixelRatio || 1);
    const { clientWidth: width, clientHeight: height } = canvas;
    canvas.width = Math.round(width * ratio);
    canvas.height = Math.round(height * ratio);
    const context = canvas.getContext("2d");
    context.setTransform(ratio, 0, 0, ratio, 0, 0);
    return { context, width, height };
  }

  function bounds(points) {
    const xs = points.map(point => point[0]);
    const ys = points.map(point => point[1]);
    return { left: Math.min(...xs), right: Math.max(...xs), top: Math.min(...ys), bottom: Math.max(...ys) };
  }

  function fitted(points, width, height, margin) {
    const box = bounds(points);
    const scale = Math.min((width - 2 * margin) / (box.right - box.left), (height - 2 * margin) / (box.bottom - box.top));
    return { scale, x: width / 2 - (box.left + box.right) / 2 * scale, y: height / 2 - (box.top + box.bottom) / 2 * scale };
  }

  function depths(count, links, starts) {
    const near = Array.from({ length: count }, () => []);
    for (const [a, b] of links) {
      near[a].push(b);
      near[b].push(a);
    }
    const parents = Array(count).fill(-1);
    const depth = Array(count).fill(-1);
    for (const start of starts) depth[start] = 0;
    const queue = [...starts];
    for (const current of queue) {
      for (const other of near[current]) {
        if (depth[other] >= 0) continue;
        depth[other] = depth[current] + 1;
        parents[other] = current;
        queue.push(other);
      }
    }
    return { parents, depth, deepest: Math.max(...depth) };
  }

  function pathTo(parents, target) {
    const path = [];
    for (let current = target; current >= 0; current = parents[current]) path.unshift(current);
    return path;
  }

  function along(path, points, progress) {
    const place = clamp(progress, 0, 1) * (path.length - 1);
    const index = Math.min(path.length - 2, Math.floor(place));
    const [ax, ay] = points[path[index]];
    const [bx, by] = points[path[index + 1]];
    const part = place - index;
    return [ax + (bx - ax) * part, ay + (by - ay) * part];
  }

  function drawComet(context, path, points, progress, project, size) {
    const tail = 16;
    for (let step = tail; step >= 0; step--) {
      const place = progress - step * 0.32 / (path.length - 1);
      if (place < 0) continue;
      const [x, y] = project(along(path, points, place));
      const side = Math.max(1, size * (1 - step / (tail + 2)));
      context.globalAlpha = (1 - step / (tail + 1)) ** 1.6;
      context.fillStyle = step ? GOLD : "#fffbe6";
      context.fillRect(x - side / 2, y - side / 2, side, side);
    }
    const [x, y] = project(along(path, points, progress));
    context.globalAlpha = 0.9;
    context.fillStyle = "#fffbe6";
    context.fillRect(x - size * 1.4, y - size * 0.12, size * 2.8, size * 0.24);
    context.fillRect(x - size * 0.12, y - size * 1.4, size * 0.24, size * 2.8);
    context.globalAlpha = 1;
  }

  function whileVisible(element, frame) {
    let running = false;
    let visible = false;
    const tick = time => {
      running = visible && frame(time) !== false;
      if (running) requestAnimationFrame(tick);
    };
    const wake = () => {
      if (running || !visible) return;
      running = true;
      requestAnimationFrame(tick);
    };
    new IntersectionObserver(([entry]) => {
      visible = entry.isIntersecting;
      wake();
    }).observe(element);
    return wake;
  }

  function sketch(context, { points, links, depth, deepest, colors, kinds }, view, progress, alpha) {
    const reach = progress * (deepest + 1);
    const project = ([x, y]) => [x * view.scale + view.x, y * view.scale + view.y];
    context.lineWidth = 1;
    for (const [a, b] of links) {
      const [from, to] = depth[a] <= depth[b] ? [a, b] : [b, a];
      const part = clamp(reach - depth[from], 0, 1);
      if (!part) continue;
      const [ax, ay] = project(points[from]);
      const [bx, by] = project(points[to]);
      context.globalAlpha = alpha * 0.5;
      context.strokeStyle = colors[to];
      context.beginPath();
      context.moveTo(ax, ay);
      context.lineTo(ax + (bx - ax) * part, ay + (by - ay) * part);
      context.stroke();
    }
    points.forEach((point, index) => {
      const part = clamp(reach - depth[index], 0, 1);
      if (!part) return;
      const [x, y] = project(point);
      const side = Math.max(1.5, DOT[kinds[index]] * clamp(view.scale * 9, 0.6, 1.6)) * overshoot(part);
      context.globalAlpha = alpha;
      context.fillStyle = colors[index];
      context.fillRect(x - side / 2, y - side / 2, side, side);
    });
    context.globalAlpha = 1;
  }

  function wholeTree(canvas) {
    const { nodes, links, colors } = window.CELESTIAL_TREE;
    const sources = nodes.flatMap((node, index) => ["root", "star"].includes(KIND[node[2]]) ? [index] : []);
    const tree = {
      points: nodes, links, kinds: nodes.map(node => node[2]), colors: nodes.map(node => colors[node[3]]),
      ...depths(nodes.length, links, sources),
    };
    const tips = nodes.flatMap((node, index) => KIND[node[2]] === "legendary" ? [index] : []);
    const base = document.createElement("canvas");
    let screen;
    let view;
    let begun;
    let comet;
    const prepare = () => {
      screen = sharpen(canvas);
      view = fitted(nodes, screen.width, screen.height, 14);
      base.width = canvas.width;
      base.height = canvas.height;
      const context = base.getContext("2d");
      context.scale(canvas.width / screen.width, canvas.height / screen.height);
      sketch(context, tree, view, 1, 0.9);
    };
    const project = ([x, y]) => [x * view.scale + view.x, y * view.scale + view.y];
    const launch = time => {
      const path = pathTo(tree.parents, tips[Math.floor(Math.random() * tips.length)]);
      comet = { path, start: time + 500, length: path.length * 95 };
    };
    const drawTrail = (path, progress) => {
      const done = Math.floor(progress * (path.length - 1));
      screen.context.strokeStyle = GOLD;
      screen.context.lineWidth = 1.6;
      screen.context.beginPath();
      path.slice(0, done + 1).forEach(index => screen.context.lineTo(...project(nodes[index])));
      screen.context.lineTo(...project(along(path, nodes, progress)));
      screen.context.stroke();
    };
    const frame = time => {
      begun ??= time;
      const { context, width, height } = screen;
      const intro = calm ? 1 : clamp((time - begun) / 3200, 0, 1);
      context.clearRect(0, 0, width, height);
      if (intro < 1) {
        sketch(context, tree, view, longBrake(intro), 0.9);
        return true;
      }
      context.drawImage(base, 0, 0, width, height);
      if (calm) return false;
      if (!comet) launch(time);
      const progress = clamp((time - comet.start) / comet.length, 0, 1);
      if (time > comet.start) {
        const fade = clamp(1 - (time - comet.start - comet.length) / 900, 0, 1);
        context.globalAlpha = fade;
        drawTrail(comet.path, picoSoft(progress));
        context.globalAlpha = 1;
        if (progress < 1) drawComet(context, comet.path, nodes, picoSoft(progress), project, 6);
        if (!fade) launch(time);
      }
      return true;
    };
    prepare();
    const wake = whileVisible(canvas, frame);
    new ResizeObserver(() => {
      prepare();
      wake();
    }).observe(canvas);
  }

  function miniature(canvas) {
    const { nodes, links, colors, sectors } = window.CELESTIAL_TREE;
    const sector = sectors.indexOf(canvas.dataset.mini);
    const members = nodes.flatMap((node, index) => node[3] === sector ? [index] : []);
    const local = new Map(members.map((member, index) => [member, index]));
    const tip = nodes[members.find(member => KIND[nodes[member][2]] === "legendary")];
    const turn = -Math.PI / 2 - Math.atan2(tip[1], tip[0]);
    const inside = links.filter(([a, b]) => local.has(a) && local.has(b)).map(([a, b]) => [local.get(a), local.get(b)]);
    const kinds = members.map(member => nodes[member][2]);
    const points = members.map(member => {
      const [x, y] = nodes[member];
      return [x * Math.cos(turn) - y * Math.sin(turn), x * Math.sin(turn) + y * Math.cos(turn)];
    });
    const tree = {
      points, links: inside, kinds, colors: members.map(() => colors[sector]),
      ...depths(members.length, inside, [kinds.indexOf(KIND.indexOf("root"))]),
    };
    const card = canvas.closest("a") ?? canvas;
    let started = calm ? -Infinity : null;
    let bright = false;
    const frame = time => {
      started ??= time;
      const { context, width, height } = sharpen(canvas);
      const progress = clamp((time - started) / 1500, 0, 1);
      sketch(context, tree, fitted(points, width, height, 8), longBrake(progress), bright ? 1 : 0.62);
      return progress < 1;
    };
    const wake = whileVisible(canvas, frame);
    const highlight = active => {
      bright = active;
      if (active && !calm) started = null;
      wake();
    };
    card.addEventListener("pointerenter", () => highlight(true));
    card.addEventListener("pointerleave", () => highlight(false));
    card.addEventListener("focus", () => highlight(true));
    card.addEventListener("blur", () => highlight(false));
    new ResizeObserver(wake).observe(canvas);
  }

  function loadImages(names, address, done) {
    const images = new Map();
    for (const name of new Set(names)) {
      const image = new Image();
      image.onload = done;
      image.src = address(name);
      images.set(name, image);
    }
    return images;
  }

  function sectorChart(root) {
    const { data, make, fill } = window.CelestialCard;
    const { nodes, links, skills, kinds, costs, required, tip, words } = data;
    const panel = root.querySelector("[data-card]");
    const guide = [...panel.children];
    const legendaries = [...document.querySelectorAll("[data-legendary]")];
    const canvas = root.querySelector("canvas");
    const tooltip = root.querySelector("[data-tooltip]");
    const announcer = root.querySelector("[data-announce]");
    const parents = nodes.map(node => node[4]);
    const depth = nodes.map((_, index) => pathTo(parents, index).length - 1);
    const deepest = Math.max(...depth);
    const buttons = [...document.querySelectorAll("[data-route]")];
    const lit = new Map();
    let screen;
    let view;
    let home;
    let begun;
    let hovered = -1;
    let pointed = new Set();
    let chosen = -1;
    let comets = [];
    let flight;

    const kindOf = index => KIND[nodes[index][2]];
    const frames = loadImages([...KIND.slice(0, 6), ...skills.flatMap(({ frame }) => frame ? [`legendary/${frame}`] : [])], name => `${data.assets}frames/${name}.png`, () => wake());
    const icons = loadImages(skills.map(skill => skill.icon), name => `${data.assets}icons/${name}.png`, () => wake());
    const skillOf = index => skills[nodes[index][3]];
    const project = ([x, y]) => [x * view.scale + view.x, y * view.scale + view.y];
    const routesTo = index => kindOf(index) === "legendary" ? required.map(keystone => [...pathTo(parents, keystone), index]) : [pathTo(parents, index)];

    function summary(index) {
      const stars = new Set(routesTo(index).flat());
      const points = [...stars].reduce((total, star) => total + costs[nodes[star][2]], 0);
      return stars.size === 1 ? words.start : words.route.replace("{skills}", stars.size - 1).replace("{points}", points);
    }

    function edges(paths) {
      const keys = new Set();
      for (const path of paths) for (let step = 1; step < path.length; step++) keys.add(`${path[step - 1]}-${path[step]}`).add(`${path[step]}-${path[step - 1]}`);
      return keys;
    }

    function drawLinks(context, reach) {
      const suggested = hovered >= 0 ? edges(routesTo(hovered)) : new Set();
      const traveled = new Set();
      for (const { path, done } of comets) for (let step = 1; step <= done; step++) traveled.add(`${path[step - 1]}-${path[step]}`).add(`${path[step]}-${path[step - 1]}`);
      const layers = [[], [], []];
      for (const [a, b] of links) {
        const key = `${a}-${b}`;
        layers[traveled.has(key) ? 2 : suggested.has(key) ? 1 : 0].push([a, b]);
      }
      const styles = [[data.color, 0.34, 1.4], ["#fff3b8", 0.9, 2], [GOLD, 1, 3]];
      layers.forEach((layer, index) => {
        const [color, alpha, width] = styles[index];
        context.strokeStyle = color;
        context.globalAlpha = alpha;
        context.lineWidth = width;
        context.beginPath();
        for (const [a, b] of layer) {
          const [from, to] = depth[a] <= depth[b] ? [a, b] : [b, a];
          const part = clamp(reach - depth[from], 0, 1);
          if (!part) continue;
          const [ax, ay] = project(nodes[from]);
          const [bx, by] = project(nodes[to]);
          context.moveTo(ax, ay);
          context.lineTo(ax + (bx - ax) * part, ay + (by - ay) * part);
        }
        context.stroke();
      });
      context.globalAlpha = 1;
    }

    function drawNode(context, index, time, reach) {
      const shown = clamp(reach - depth[index], 0, 1);
      if (!shown) return;
      const [x, y] = project(nodes[index]);
      const [, , kind, , , hole] = nodes[index];
      const { icon, frame } = skillOf(index);
      const isLit = lit.has(index);
      const pop = isLit && !calm ? clamp((time - lit.get(index)) / 520, 0, 1) : 1;
      const grow = index === hovered ? 1.18 : 1;
      const side = SIZE[kind] * view.scale * overshoot(shown) * grow * (isLit ? 0.7 + 0.3 * overshoot(pop) : 1);
      if (x < -side || y < -side || x > screen.width + side || y > screen.height + side) return;
      const image = frames.get(frame ? `legendary/${frame}` : KIND[kind]);
      const picture = icons.get(icon);
      const awake = isLit || pointed.has(index) || KIND[kind] === "root";
      context.imageSmoothingEnabled = side < 128;
      if (image.complete && image.naturalWidth) {
        const tile = image.naturalHeight;
        context.drawImage(image, tile, 0, tile, tile, x - side / 2, y - side / 2, side, side);
        context.drawImage(image, awake ? tile * 2 : 0, 0, tile, tile, x - side / 2, y - side / 2, side, side);
      }
      if (picture.complete && picture.naturalWidth && side > 15) {
        context.globalAlpha = awake ? 1 : 0.72;
        context.drawImage(picture, x - side / 4, y - side / 4, side / 2, side / 2);
        context.globalAlpha = 1;
      }
      if (hole) drawSwirl(context, x, y, side, time);
      if (pop < 1) drawBurst(context, x, y, side, pop);
    }

    function drawSwirl(context, x, y, side, time) {
      const turn = calm ? 0 : time / 1400;
      context.fillStyle = "#cda8ff";
      for (let mote = 0; mote < 6; mote++) {
        const angle = turn + mote * Math.PI / 3;
        const size = Math.max(1.5, side * 0.05);
        context.fillRect(x + Math.cos(angle) * side * 0.62 - size / 2, y + Math.sin(angle) * side * 0.62 - size / 2, size, size);
      }
    }

    function drawBurst(context, x, y, side, progress) {
      context.fillStyle = GOLD;
      context.globalAlpha = 1 - progress;
      for (let ray = 0; ray < 8; ray++) {
        const angle = ray * Math.PI / 4;
        const reach = side * (0.4 + 0.6 * longBrake(progress));
        context.fillRect(x + Math.cos(angle) * reach - 2, y + Math.sin(angle) * reach - 2, 4, 4);
      }
      context.globalAlpha = 1;
    }

    function advanceComets(time) {
      for (const comet of comets) {
        comet.progress = calm ? 1 : picoSoft(clamp((time - comet.start) / comet.length, 0, 1));
        const done = Math.floor(comet.progress * (comet.path.length - 1) + 0.001);
        for (let step = 0; step <= done; step++) if (!lit.has(comet.path[step])) lit.set(comet.path[step], time);
        comet.done = done;
      }
    }

    function moveCamera(time) {
      if (!flight) return;
      flight.start ??= time;
      const part = calm ? 1 : longBrake(clamp((time - flight.start) / 650, 0, 1));
      for (const key of ["scale", "x", "y"]) view[key] = flight.from[key] + (flight.to[key] - flight.from[key]) * part;
      if (part >= 1) flight = null;
      canvas.classList.toggle("zoomed", view.scale > home.scale * 1.05);
      placeTooltip();
    }

    function frame(time) {
      begun ??= time;
      const intro = calm ? 1 : clamp((time - begun) / 2400, 0, 1);
      const reach = longBrake(intro) * (deepest + 1);
      const { context, width, height } = screen;
      moveCamera(time);
      advanceComets(time);
      context.clearRect(0, 0, width, height);
      drawLinks(context, reach);
      nodes.forEach((_, index) => index !== hovered && drawNode(context, index, time, reach));
      for (const { path, progress } of comets) if (progress > 0 && progress < 1) drawComet(context, path, nodes, progress, project, clamp(26 * view.scale, 7, 18));
      if (hovered >= 0) drawNode(context, hovered, time, reach);
      return !calm;
    }

    const wake = whileVisible(canvas, frame);

    function describe(index) {
      fill(panel, nodes[index][3], make("p", "card__route", summary(index)));
    }

    function choose(index) {
      chosen = index;
      describe(index);
      lit.clear();
      comets = routesTo(index).map(path => ({ path, start: performance.now(), length: clamp(path.length * 95, 900, 3000), progress: 0, done: 0 })).filter(({ path }) => path.length > 1);
      for (const button of buttons) if (button.hasAttribute("aria-pressed")) button.setAttribute("aria-pressed", Number(button.dataset.route) === index);
      announcer.textContent = `${skillOf(index).name}. ${summary(index)}`;
      wake();
    }

    function clear() {
      chosen = -1;
      comets = [];
      lit.clear();
      delete panel.dataset.kind;
      panel.replaceChildren(...guide);
      for (const button of buttons) if (button.hasAttribute("aria-pressed")) button.setAttribute("aria-pressed", false);
      wake();
    }

    function showLegendary(skill) {
      nodes[tip][3] = skill;
      for (const button of legendaries) if (button.hasAttribute("aria-pressed")) button.setAttribute("aria-pressed", Number(button.dataset.legendary) === skill);
      travel(tip);
    }

    function travel(index) {
      point(-1);
      fit();
      choose(index);
      root.querySelector(".chart__stage").scrollIntoView({ block: "nearest", behavior: calm ? "auto" : "smooth" });
    }

    function point(index) {
      if (index === hovered) return;
      hovered = index;
      pointed = new Set(index < 0 ? [] : routesTo(index).flat());
      canvas.classList.toggle("over", index >= 0);
      tooltip.hidden = index < 0;
      if (index >= 0) {
        const { name, kind, text = "", effects = [] } = skillOf(index);
        const list = make("ul", "effects", ...effects.map(([phrase, mood]) => make("li", mood, phrase)));
        const body = effects.length ? list : make("p", "", text);
        tooltip.dataset.kind = kindOf(index);
        tooltip.replaceChildren(make("strong", "", name), make("p", "", kinds[kind]), body, make("p", "tooltip__route", summary(index)));
        placeTooltip();
      }
      wake();
    }

    function placeTooltip() {
      if (hovered < 0) return;
      const [x, y] = project(nodes[hovered]);
      const gap = SIZE[nodes[hovered][2]] * view.scale * 0.62 + 10;
      const { offsetWidth: width, offsetHeight: height } = tooltip;
      const left = x + gap + width < screen.width - 8 ? x + gap : x - gap - width;
      tooltip.style.translate = `${clamp(left, 8, Math.max(8, screen.width - width - 8))}px ${clamp(y - height / 2, 8, Math.max(8, screen.height - height - 8))}px`;
    }

    function nodeAt(event) {
      const box = canvas.getBoundingClientRect();
      const x = event.clientX - box.left;
      const y = event.clientY - box.top;
      let best = -1;
      let closest = Infinity;
      nodes.forEach((node, index) => {
        const [nx, ny] = project(node);
        const distance = Math.hypot(nx - x, ny - y);
        if (distance < Math.max(SIZE[node[2]] * view.scale * 0.55, 14) && distance < closest) {
          best = index;
          closest = distance;
        }
      });
      return best;
    }

    function zoom(factor, x = screen.width / 2, y = screen.height / 2) {
      const from = flight ? flight.to : view;
      const scale = clamp(from.scale * factor, home.scale * 0.8, home.scale * 6);
      const ratio = scale / from.scale;
      flight = { from: { ...view }, to: { scale, x: x - (x - from.x) * ratio, y: y - (y - from.y) * ratio } };
      wake();
    }

    function fit() {
      flight = { from: { ...view }, to: { ...home } };
      wake();
    }

    function reveal(index) {
      const [x, y] = project(nodes[index]);
      if (x > 40 && y > 40 && x < screen.width - 40 && y < screen.height - 40) return;
      flight = { from: { ...view }, to: { scale: view.scale, x: view.x + screen.width / 2 - x, y: view.y + screen.height / 2 - y } };
    }

    function step(dx, dy) {
      if (hovered < 0) return point(0);
      const [x, y] = nodes[hovered];
      let best = -1;
      let score = Infinity;
      nodes.forEach((node, index) => {
        const ahead = (node[0] - x) * dx + (node[1] - y) * dy;
        const aside = Math.abs((node[0] - x) * dy) + Math.abs((node[1] - y) * dx);
        if (ahead > 1 && ahead + aside * 2 < score) {
          best = index;
          score = ahead + aside * 2;
        }
      });
      if (best < 0) return;
      point(best);
      reveal(best);
      announcer.textContent = [skillOf(best).name, ...(skillOf(best).effects ?? [[skillOf(best).text]]).map(effect => effect[0]), summary(best)].join(". ");
    }

    function setupPointer() {
      let drag = null;
      canvas.addEventListener("pointerdown", event => {
        drag = { x: event.clientX, y: event.clientY, from: { ...view }, moved: false };
        canvas.setPointerCapture(event.pointerId);
      });
      canvas.addEventListener("pointermove", event => {
        if (!drag) return point(nodeAt(event));
        const dx = event.clientX - drag.x;
        const dy = event.clientY - drag.y;
        if (!drag.moved && Math.hypot(dx, dy) < 6) return;
        drag.moved = true;
        flight = null;
        Object.assign(view, { x: drag.from.x + dx, y: drag.from.y + dy });
        placeTooltip();
        wake();
      });
      canvas.addEventListener("pointerup", event => {
        const index = nodeAt(event);
        if (drag && !drag.moved) {
          point(index);
          if (index >= 0) choose(index);
          else clear();
        }
        drag = null;
      });
      canvas.addEventListener("pointercancel", () => { drag = null; });
      canvas.addEventListener("pointerleave", event => { if (event.pointerType === "mouse") point(-1); });
      canvas.addEventListener("wheel", event => {
        if (!event.ctrlKey) return;
        event.preventDefault();
        const box = canvas.getBoundingClientRect();
        zoom(event.deltaY < 0 ? 1.25 : 0.8, event.clientX - box.left, event.clientY - box.top);
      }, { passive: false });
    }

    function setupKeys() {
      const actions = {
        ArrowUp: () => step(0, -1), ArrowDown: () => step(0, 1), ArrowLeft: () => step(-1, 0), ArrowRight: () => step(1, 0),
        Enter: () => hovered >= 0 && choose(hovered), " ": () => hovered >= 0 && choose(hovered),
        Escape: () => { point(-1); clear(); }, "+": () => zoom(1.5), "=": () => zoom(1.5), "-": () => zoom(1 / 1.5), 0: fit,
      };
      canvas.addEventListener("keydown", event => {
        const action = actions[event.key];
        if (!action || event.ctrlKey || event.metaKey) return;
        event.preventDefault();
        action();
      });
      canvas.addEventListener("blur", () => point(-1));
    }

    function setupButtons() {
      const zooms = { in: () => zoom(1.5), out: () => zoom(1 / 1.5), fit };
      for (const button of root.querySelectorAll("[data-zoom]")) button.addEventListener("click", zooms[button.dataset.zoom]);
      for (const button of buttons) {
        button.addEventListener("click", () => {
          const index = Number(button.dataset.route);
          if (chosen === index && button.getAttribute("aria-pressed") === "true") return clear();
          travel(index);
        });
      }
      for (const button of legendaries) button.addEventListener("click", () => showLegendary(Number(button.dataset.legendary)));
      for (const button of root.querySelectorAll("[data-skill]")) {
        button.addEventListener("click", () => {
          clear();
          fill(panel, Number(button.dataset.skill));
          panel.scrollIntoView({ block: "nearest", behavior: calm ? "auto" : "smooth" });
        });
      }
    }

    new ResizeObserver(() => {
      screen = sharpen(canvas);
      home = fitted(nodes, screen.width, screen.height, 44);
      view = { ...home };
      flight = null;
      wake();
    }).observe(canvas);
    screen = sharpen(canvas);
    home = fitted(nodes, screen.width, screen.height, 44);
    view = { ...home };
    setupPointer();
    setupKeys();
    setupButtons();
    window.CelestialCard.show = travel;
  }

  document.querySelectorAll("[data-tree]").forEach(wholeTree);
  document.querySelectorAll("[data-mini]").forEach(miniature);
  document.querySelectorAll("[data-chart]").forEach(sectorChart);
})();
