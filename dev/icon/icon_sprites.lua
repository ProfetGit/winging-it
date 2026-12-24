-- Winging It icon art drawn in Aseprite, on the 128 x 128 grid of the in-jar icon: the two big wind hooks (one drawn,
-- the other is its mirror) as a frame sheet, and the cloud that sets the pilot's dark suit off the sky.
--   aseprite -b --script dev/icon/icon_sprites.lua
local OUT = "/home/emppu/Projects/Minecraft Datapacks/mods/WingingIt/dev/icon/sprites/"
local rgba = app.pixelColor.rgba
local function col(hex) return rgba(tonumber(hex:sub(2, 3), 16), tonumber(hex:sub(4, 5), 16), tonumber(hex:sub(6, 7), 16), 255) end
local function save(img, name)
  local spr = Sprite(img.width, img.height, ColorMode.RGB)
  spr.cels[1].image = img
  spr:saveAs(OUT .. name .. ".aseprite")
  spr:saveCopyAs(OUT .. name .. ".png")
  spr:close()
end

-- the hook: up from the lower corner, past the wing tip, curling over inwards. Control points, smoothed.
local P = { { 40, 134 }, { 24, 122 }, { 11, 104 }, { 6, 84 }, { 7, 66 }, { 12, 50 }, { 15, 34 }, { 15, 20 }, { 12, 10 },
  { 7, 7 }, { 3, 11 }, { 3, 17 }, { 6, 20 }, { 9, 18 } }
local path = {}
for i = 1, #P - 1 do
  local a, b, c, d = P[math.max(1, i - 1)], P[i], P[i + 1], P[math.min(#P, i + 2)]
  for s = 0, 39 do
    local t = s / 40
    local function f(k)
      return 0.5 * (2 * b[k] + (c[k] - a[k]) * t + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t)
    end
    local x, y = f(1), f(2)
    local last = path[#path]
    if not last or (x - last[1]) ^ 2 + (y - last[2]) ^ 2 >= 0.8 then path[#path + 1] = { x, y } end
  end
end

local FRAMES, W, H = 36, 40, 128
local TAIL = math.floor(#path * 0.75)
local sheet = Image(W * FRAMES, H, ColorMode.RGB)
local WHITE, SOFT = col("#FFFFFF"), col("#BBDDF8")
for f = 0, FRAMES - 1 do
  local head = math.floor((#path + TAIL) * (f + 1) / (FRAMES + 1) + 0.5)
  local from, to = math.max(1, head - TAIL + 1), math.min(#path, head)
  local img = Image(W, H, ColorMode.RGB)
  -- a round brush that thins towards the tail; the soft edge (one pixel to the lower right) goes down first
  local function brush(p, w, c, off)
    local r = w / 2
    for y = math.floor(p[2] - r), math.ceil(p[2] + r) do
      for x = math.floor(p[1] - r), math.ceil(p[1] + r) do
        if (x + 0.5 - p[1]) ^ 2 + (y + 0.5 - p[2]) ^ 2 <= r * r + 0.1 and x + off >= 0 and x + off < W and y + off >= 0 and y + off < H then
          img:drawPixel(x + off, y + off, c)
        end
      end
    end
  end
  if to - from > 12 then
    for pass = 1, 2 do
      for i = from, to do
        local k = (i - from) / (to - from)
        local w = k < 0.16 and 1.5 or k < 0.34 and 2.5 or k < 0.86 and 3.8 or 3
        brush(path[i], w, pass == 1 and SOFT or WHITE, pass == 1 and 1 or 0)
      end
    end
  end
  sheet:drawImage(img, Point(f * W, 0))
end
save(sheet, "hook")

-- a flat-bottomed pixel cloud, drawn on the 64 grid (2 icon pixels a cell)
local img = Image(64, 64, ColorMode.RGB)
local puffs = { { 11, 47, 4.5 }, { 18, 43, 6.5 }, { 30, 41, 8 }, { 44, 42, 7.5 }, { 53, 47, 4.5 } }
local function inside(x, y, grow)
  if y > 50 + grow then return false end
  for _, p in ipairs(puffs) do
    if (x + 0.5 - p[1]) ^ 2 + (y + 0.5 - p[2]) ^ 2 <= (p[3] + grow) ^ 2 then return true end
  end
  return x >= 11 - grow and x <= 52 + grow and y >= 45 - grow
end
for y = 0, 63 do
  for x = 0, 63 do
    if inside(x, y, 0) then
      img:drawPixel(x, y, y >= 49 and col("#A3D0F3") or y >= 46 and col("#C6E3F9") or col("#E4F3FD"))
    elseif inside(x, y, 1.6) then
      img:drawPixel(x, y, col("#7DB9EA"))
    end
  end
end
save(img, "cloud")
