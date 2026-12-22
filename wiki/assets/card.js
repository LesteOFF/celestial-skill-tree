(() => {
  const source = document.getElementById("chart-data");
  if (!source) return;
  const data = JSON.parse(source.textContent);
  const { skills, nodes, kinds, words } = data;
  const dialog = document.querySelector("[data-dialog]");

  function make(tag, name, ...children) {
    const element = document.createElement(tag);
    if (name) element.className = name;
    element.append(...children);
    return element;
  }

  function frameOf({ kind, frame }) {
    return frame ? `legendary/${frame}` : kind === "black_hole" ? "notable" : kind;
  }

  function picture(skill) {
    const layer = `url("${data.assets}frames/${frameOf(skill)}.png")`;
    const image = make("img");
    image.src = `${data.assets}icons/${skill.icon}.png`;
    image.alt = "";
    const node = make("span", "node", image);
    node.style.backgroundImage = `${layer}, ${layer}`;
    return node;
  }

  function effects({ effects: list = [] }) {
    return make("ul", "effects", ...list.map(([phrase, mood]) => make("li", mood, phrase)));
  }

  function values({ variants = [] }) {
    if (!variants.length) return [];
    if (variants.length === 1) return [make("p", "card__note", words.same)];
    const rows = variants.map(([label, phrases]) => make("div", "", make("dt", "", label), make("dd", "", ...phrases.map(phrase => make("span", "", phrase)))));
    return [make("h4", "", words.values), make("dl", "values", ...rows)];
  }

  function world(skill) {
    const text = skill.world ?? (skill.kind === "legendary" ? words.legendary : "");
    return text ? [make("h4", "", words.world), make("p", "card__note", text)] : [];
  }

  function fill(host, index, ...extra) {
    const skill = skills[index];
    const kind = make("p", "kind", kinds[skill.kind]);
    if (skill.needs) kind.append(make("span", "tag tag--mod", skill.needs));
    host.dataset.kind = skill.kind;
    host.replaceChildren(
      make("header", "card__head", picture(skill), make("div", "", make("h3", "", skill.name), kind)),
      ...(skill.text ? [make("p", "", skill.text)] : []),
      ...(skill.effects ? [effects(skill)] : []), ...extra, ...values(skill), ...world(skill));
    host.scrollTop = 0;
  }

  function button(label, name, action) {
    const element = make("button", name, label);
    element.type = "button";
    element.addEventListener("click", action);
    return element;
  }

  function open(index) {
    const place = nodes.findIndex(node => node[3] === index);
    const show = button(words.show, "button button--small", () => {
      dialog.close();
      api.show(place);
    });
    const actions = make("p", "card__actions", ...(place >= 0 ? [show] : []), button(words.close, "button button--small button--quiet", () => dialog.close()));
    fill(dialog, index);
    dialog.append(actions);
    dialog.showModal();
    dialog.scrollTop = 0;
  }

  function openFromAddress() {
    const target = /^#(skill|legendary)-/.test(location.hash) && document.getElementById(location.hash.slice(1));
    if (!target) return;
    if (target.matches("details")) {
      target.open = true;
      target.scrollIntoView();
    } else {
      target.querySelector("[data-skill]")?.click();
    }
  }

  const api = { data, make, fill, open, show() {} };
  window.CelestialCard = api;
  dialog.addEventListener("click", event => { if (event.target === dialog) dialog.close(); });
  for (const trigger of document.querySelectorAll("[data-skill]")) {
    if (!trigger.closest("[data-chart]")) trigger.addEventListener("click", () => open(Number(trigger.dataset.skill)));
  }
  addEventListener("load", openFromAddress);
})();
