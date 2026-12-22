(() => {
  const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;
  const find = (selector, root = document) => root.querySelector(selector);
  const all = (selector, root = document) => [...root.querySelectorAll(selector)];
  const plain = text => text.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toLowerCase();

  function setupMenu() {
    const button = find("[data-menu]");
    const toggle = open => {
      document.body.classList.toggle("menu-open", open);
      button.setAttribute("aria-expanded", open);
    };
    button.addEventListener("click", () => toggle(!document.body.classList.contains("menu-open")));
    document.addEventListener("keydown", event => {
      if (event.key === "Escape" && document.body.classList.contains("menu-open")) {
        toggle(false);
        button.focus();
      }
    });
    document.addEventListener("click", event => {
      if (!event.target.closest(".side, [data-menu]") || event.target.closest(".side a")) toggle(false);
    });
  }

  function setupPageFilter() {
    const input = find("[data-filter]");
    const groups = all(".pages details").map(element => ({ element, open: element.open, items: all("li", element) }));
    input.addEventListener("input", () => {
      const wanted = plain(input.value.trim());
      let shown = 0;
      for (const { element, open, items } of groups) {
        const matches = items.filter(item => {
          item.hidden = !plain(item.textContent).includes(wanted);
          return !item.hidden;
        });
        element.hidden = !matches.length;
        element.open = wanted ? true : open;
        shown += matches.length;
      }
      find("[data-filter-empty]").hidden = shown > 0;
    });
  }

  function setupContents() {
    const list = find("[data-toc]");
    const sections = all(".block");
    const links = sections.map(section => {
      const link = document.createElement("a");
      const count = document.createElement("span");
      link.href = `#${section.id}`;
      link.append(section.dataset.title);
      count.textContent = section.dataset.count;
      link.append(count);
      const item = document.createElement("li");
      item.append(link);
      list.append(item);
      return link;
    });
    find(".toc").hidden = sections.length < 2;
    const mark = () => {
      const atEnd = innerHeight + scrollY >= document.documentElement.scrollHeight - 4;
      const passed = sections.filter(section => section.getBoundingClientRect().top < innerHeight * 0.35).length;
      const current = atEnd ? sections.length - 1 : Math.max(0, passed - 1);
      links.forEach((link, index) => index === current ? link.setAttribute("aria-current", "true") : link.removeAttribute("aria-current"));
    };
    addEventListener("scroll", mark, { passive: true });
    mark();
  }

  function setupCopy() {
    for (const button of all("[data-copy]")) {
      const label = button.textContent;
      button.addEventListener("click", async () => {
        const code = find("code", button.closest("figure"));
        try {
          await navigator.clipboard.writeText(code.textContent);
          button.textContent = button.dataset.done;
          setTimeout(() => { button.textContent = label; }, 1800);
        } catch {
          getSelection().selectAllChildren(code);
        }
      });
    }
  }

  function setupStars() {
    const canvas = find("[data-stars]");
    const context = canvas.getContext("2d");
    let stars = [];
    let visible = true;
    const resize = () => {
      canvas.width = canvas.clientWidth;
      canvas.height = canvas.clientHeight;
      stars = Array.from({ length: Math.round(canvas.width * canvas.height / 9000) }, () => ({
        x: Math.random() * canvas.width, y: Math.random() * canvas.height,
        size: 1 + Math.floor(Math.random() * 3), phase: Math.random() * 6.3, drift: 3 + Math.random() * 6,
      }));
      draw(0);
    };
    const draw = time => {
      context.clearRect(0, 0, canvas.width, canvas.height);
      for (const star of stars) {
        const y = (star.y - time / 1000 * star.drift) % canvas.height;
        context.globalAlpha = 0.35 + 0.4 * Math.sin(time / 900 + star.phase) ** 2;
        context.fillStyle = star.size > 2 ? "#f3d15c" : "#cfd8ff";
        context.fillRect(Math.round(star.x), Math.round(y < 0 ? y + canvas.height : y), star.size, star.size);
      }
    };
    const loop = time => {
      if (!visible) return;
      draw(time);
      requestAnimationFrame(loop);
    };
    new ResizeObserver(resize).observe(canvas);
    if (calm) return;
    new IntersectionObserver(([entry]) => {
      const wasVisible = visible;
      visible = entry.isIntersecting;
      if (visible && !wasVisible) requestAnimationFrame(loop);
    }).observe(canvas);
    requestAnimationFrame(loop);
  }

  function setupJourney() {
    const journey = find("[data-journey]");
    if (!journey || calm) return;
    const steps = all("li", journey);
    const comet = document.createElement("li");
    comet.className = "journey__comet";
    comet.setAttribute("aria-hidden", "true");
    journey.append(comet);
    journey.classList.add("walking");
    const walk = () => {
      const { top, height } = journey.getBoundingClientRect();
      const length = height - 72;
      const reached = Math.min(length, Math.max(0, innerHeight * 0.62 - top - 36));
      journey.style.setProperty("--walk", reached / length);
      comet.style.translate = `0 ${reached}px`;
      for (const step of steps) step.classList.toggle("lit", step.offsetTop + step.offsetHeight / 2 - 36 <= reached + 8);
    };
    addEventListener("scroll", walk, { passive: true });
    addEventListener("resize", walk);
    walk();
  }

  function setupDrawings() {
    const drawings = all(".glyph");
    if (!drawings.length || calm) return;
    const observer = new IntersectionObserver(entries => {
      for (const { target, isIntersecting } of entries) {
        if (!isIntersecting) continue;
        target.classList.replace("waiting", "seen");
        observer.unobserve(target);
      }
    }, { threshold: 0.35 });
    for (const drawing of drawings) {
      drawing.classList.add("waiting");
      observer.observe(drawing);
    }
  }

  function setupSkillFilter() {
    const form = find("[data-skill-filter]");
    if (!form) return;
    const groups = all("[data-group]").map(element => ({ element, name: find("h3", element).textContent }));
    const skills = groups.flatMap(group => all("[data-skill]", group.element).map(element => ({
      element, group, words: plain(`${element.textContent} ${group.name}`),
    })));
    const result = find("[data-result]");
    const apply = () => {
      const { q, sector, kind, plain: withoutMods } = form.elements;
      const words = plain(q.value).split(/\s+/).filter(Boolean);
      const filled = new Set();
      let shown = 0;
      for (const { element, group, words: text } of skills) {
        const { dataset } = element;
        const match = words.every(word => text.includes(word)) && (!sector.value || dataset.sector === sector.value)
          && (!kind.value || dataset.kind === kind.value) && !(withoutMods.checked && dataset.modded === "1");
        element.hidden = !match;
        if (match) {
          shown += 1;
          filled.add(group);
        }
      }
      for (const group of groups) group.element.hidden = !filled.has(group);
      result.textContent = result.dataset.words.replace("{n}", shown);
      find("[data-empty]").hidden = shown > 0;
    };
    form.elements.q.value = new URLSearchParams(location.search).get("q") ?? "";
    form.addEventListener("input", apply);
    form.addEventListener("submit", event => event.preventDefault());
    find("[data-clear]").addEventListener("click", () => {
      form.elements.q.value = "";
      form.reset();
      apply();
      form.elements.q.focus();
    });
    apply();
  }

  function keepPlaceInOtherLanguage() {
    const link = find(".side a[hreflang]");
    link.addEventListener("click", () => {
      link.href = link.getAttribute("href").split(/[?#]/)[0] + location.search + location.hash;
    });
  }

  function setupClips() {
    const stillOnly = matchMedia("(prefers-reduced-motion: reduce)").matches;
    const onScreen = new IntersectionObserver(entries => {
      for (const { target, isIntersecting } of entries) {
        if (isIntersecting) target.play().catch(() => { target.controls = true; });
        else target.pause();
      }
    }, { threshold: .25 });
    for (const clip of document.querySelectorAll("[data-clip]")) {
      const tab = clip.closest("details");
      tab.querySelector("summary").addEventListener("click", () => requestAnimationFrame(() => {
        if (tab.open) tab.scrollIntoView({ block: "nearest" });
      }));
      if (stillOnly) {
        clip.controls = true;
        continue;
      }
      onScreen.observe(clip);
      tab.addEventListener("toggle", () => { clip.currentTime = 0; });
    }
  }

  setupMenu();
  setupClips();
  setupPageFilter();
  setupContents();
  setupCopy();
  setupStars();
  setupJourney();
  setupDrawings();
  setupSkillFilter();
  keepPlaceInOtherLanguage();
})();
