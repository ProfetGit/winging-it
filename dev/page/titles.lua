-- Winging It's section titles and divider for the store page: the Description Kit's layout (plate, wooden spar,
-- wind-curl caps, ink outline) in the banner's colours. aseprite --batch --script dev/page/titles.lua
local HERE = app.fs.filePath(debug.getinfo(1, "S").source:sub(2))
local MOD = app.fs.normalizePath(app.fs.joinPath(HERE, "../.."))
local ROOT = app.fs.normalizePath(app.fs.joinPath(MOD, "../.."))
dofile(app.fs.joinPath(ROOT, ".claude/skills/pack-icon-animation/assets/pixel_art.lua"))
local SPR, OUT = app.fs.joinPath(HERE, "art/title_"), app.fs.joinPath(MOD, "docs/desc/")
app.fs.makeAllDirectories(app.fs.joinPath(HERE, "art"))
local STYLE = { bands = { "#FFF7E3", "#FFF7E3", "#F2E2C0", "#F2E2C0", "#F2E2C0", "#DDBE8C", "#DDBE8C", "#DDBE8C", "#C89A62", "#C89A62" },
                extrude = { "#8A5A3A", "#6B4522" }, outline = "#1B1D36" }
local W, CAP, PADX, PADY = 384, 3, 10, 2
local INK, PLATE, EDGE = "#1B1D36", "#4E9BDB", "#3A79B4"
local STRIP = { { "aaaaaaaa", "bbbbbbcb", "dddddddd" }, { a = "#DDBE8C", b = "#8A5A3A", c = "#DDBE8C", d = "#6B4522" } }
local CURL = {
  "................",
  "................",
  ".....WWWWW......",
  "....WWwwwWW.....",
  "...WWw....WW....",
  "...WW.WW..wW....",
  "...wW.wWW..W....",
  "....W...w..Ww...",
  "....wW....wWw...",
  ".....WWWWWWW....",
  "..wwWWwwwWWw....",
  "wWWWw......Ww...",
  "............WWWw",
  "..............ww",
  "................",
  "................",
}
local CLOUD = { "..aa....", ".aaaa.a.", "aaaaaaaa", "bbbbbbbb" }

local function rgb(h) return app.pixelColor.rgba(tonumber(h:sub(2, 3), 16), tonumber(h:sub(4, 5), 16), tonumber(h:sub(6, 7), 16), 255) end
local function solid(im, x, y) return x >= 0 and y >= 0 and x < im.width and y < im.height and app.pixelColor.rgbaA(im:getPixel(x, y)) > 0 end
local function stamp(im, src, x, y)
  for it in src:pixels() do if app.pixelColor.rgbaA(it()) > 0 then im:drawPixel(x + it.x, y + it.y, it()) end end
end
local function art(rows, cols, mirror)
  local im = Image(#rows[1], #rows, ColorMode.RGB)
  for y, row in ipairs(rows) do for x = 1, #row do
    local c = cols[row:sub(x, x)]
    if c then im:drawPixel(mirror and (#row - x) or (x - 1), y - 1, rgb(c)) end
  end end
  return im
end
local function outline(im)
  local ring = {}
  for y = 0, im.height - 1 do for x = 0, im.width - 1 do
    if not solid(im, x, y) then
      for dy = -1, 1 do for dx = -1, 1 do if solid(im, x + dx, y + dy) then ring[#ring + 1] = { x, y } goto next end end end
    end
    ::next::
  end end
  for _, p in ipairs(ring) do im:drawPixel(p[1], p[2], rgb(INK)) end
end
local function strip(im, x0, x1, cy)
  for x = x0, x1 - 1 do for r, row in ipairs(STRIP[1]) do
    local c = row:sub((x - x0) % 8 + 1, (x - x0) % 8 + 1)
    im:drawPixel(x, cy - 1 + r - 1, rgb(STRIP[2][c]))
  end end
end
local curlL, curlR = art(CURL, { W = "#FFFFFF", w = "#B9DCF6" }, false), art(CURL, { W = "#FFFFFF", w = "#B9DCF6" }, true)
local function save(im, name)
  local s = Sprite(im.width, im.height, ColorMode.RGB)
  s.cels[1].image = im
  s:resize(im.width * 4, im.height * 4)
  s:saveCopyAs(OUT .. name .. ".webp")
  s:close()
end
for _, t in ipairs { "FEATURES", "SETTINGS", "SUPPORT", "LICENSE", "MORE FROM PROFET" } do
  local slug = t:lower():gsub("[^a-z]+", "-")
  PA.title_sprite(SPR .. slug, t, STYLE)
  local letters = Image { fromFile = SPR .. slug .. ".png" }
  local pw, ph = letters.width + 2 * PADX, letters.height + 2 * PADY
  local h = ph + 4
  local cy, px = h // 2, (W - pw) // 2
  local im = Image(W, h, ColorMode.RGB)
  strip(im, CAP + 8, px + 2, cy)
  strip(im, px + pw - 2, W - CAP - 8, cy)
  stamp(im, curlL, CAP, cy - 8)
  stamp(im, curlR, W - CAP - 16, cy - 8)
  outline(im)
  local plate = Image(W, h, ColorMode.RGB)
  local cut = { [0] = 2, [1] = 1, [ph - 1] = 2, [ph - 2] = 1 }
  for y = 0, ph - 1 do local c = cut[y] or 0 for x = c, pw - 1 - c do
    local up, down = cut[y - 1] or (y == 0 and pw) or 0, cut[y + 1] or (y == ph - 1 and pw) or 0
    local rim = x == c or x == pw - 1 - c or x < math.max(up, down) or x > pw - 1 - math.max(up, down)
    plate:drawPixel(px + x, 2 + y, rgb(rim and EDGE or PLATE))
  end end
  stamp(plate, art(CLOUD, { a = "#DCEFFD", b = "#B9DCF6" }), px + 2, 4)
  stamp(plate, art(CLOUD, { a = "#DCEFFD", b = "#B9DCF6" }), px + pw - 10, 2 + ph - 7)
  stamp(plate, letters, px + PADX, 2 + PADY)
  outline(plate)
  stamp(im, plate, 0, 0)
  save(im, "title-" .. slug)
end
local im = Image(W, 20, ColorMode.RGB)
strip(im, CAP + 8, W - CAP - 8, 10)
stamp(im, curlL, CAP, 2)
stamp(im, curlR, W - CAP - 16, 2)
outline(im)
local mid = Image(W, 20, ColorMode.RGB)
stamp(mid, curlL, W // 2 - 8, 2)
outline(mid)
stamp(im, mid, 0, 0)
save(im, "divider")
print("titles ok")
