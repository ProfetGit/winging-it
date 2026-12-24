-- Textures of the glider: wing cloth (and torn), wing frame, held bundle, item icon. Run by run.sh:
-- aseprite -b --script-param art=<dev/art> --script-param res=<assets/wingingit> --script paint.lua
local ART, RES = app.params.art, app.params.res
local SRC = ART .. "/src"
local pc = app.pixelColor
local function hex(h) return pc.rgba(tonumber(h:sub(1,2),16), tonumber(h:sub(3,4),16), tonumber(h:sub(5,6),16), 255) end
local function g(v) v = math.max(0, math.min(255, math.floor(v + 0.5))); return pc.rgba(v, v, v, 255) end
local CLEAR = pc.rgba(0, 0, 0, 0)
-- the shaded wool is slightly tan, so it stays wool once dyed cream
local function warm(v) return pc.rgba(math.min(255, math.floor(v * 1.08 + 0.5)), math.floor(v * 0.995 + 0.5), math.floor(v * 0.85 + 0.5), 255) end

local function new(n) local i = Image(n, n, ColorMode.RGB); i:clear(); return i end
local function fill(img, x0, y0, w, h, fn)
  for y = 0, h - 1 do for x = 0, w - 1 do local c = fn(x, y); if c then img:drawPixel(x0 + x, y0 + y, c) end end end
end
local function save(img, source, png)
  local s = Sprite(img.width, img.height, ColorMode.RGB)
  s.cels[1].image = img
  if source then s.filename = source; s:saveAs(source) end
  s:saveCopyAs(png)
  s:close()
end

-- quiet weaves: regular short dashes, no speckle
local function weaveLight(x, z)
  if z % 2 == 0 and (x + z) % 4 < 2 then return 242 end
  if z % 2 == 1 and (x + z) % 8 == 1 then return 255 end
  return 249
end
local function weaveDark(x, z)
  if z % 2 == 0 and (x + z) % 4 < 2 then return 184 end
  return 190
end
local SEAM = 171

-- the wing -----------------------------------------------------------------
-- plan of one half (mirrored): panel edges along |x|, how far each panel sits back
local COLS = {{0, 4, 0, 4}, {4, 12, 0, 1}, {12, 19, 1, 2}, {19, 25, 2, 3}, {25, 28, 2, 4}}
local function colof(x)
  local ax = math.floor(math.abs(x + 0.5))
  for i, c in ipairs(COLS) do if ax >= c[1] and ax < c[2] then return i, c, ax end end
end
local function wing(x, z)
  local i, c, ax = colof(x)
  if not i then return warm(SEAM) end
  local zz = z - c[3]
  local r, z0, z1 = 1, -10, -4
  if zz >= 2 then r, z0, z1 = 3, 3, 8 elseif zz >= -3 then r, z0, z1 = 2, -2, 1 end
  local seamx = i > 1 and i < 5 and ax == c[1] or (i < 4 and ax == c[2] - 1)
  if zz == -4 or zz == -3 or zz == 1 or zz == 2 or seamx then return warm(SEAM) end
  if i == 5 then return g(weaveDark(x + 32, z + 20)) end
  if (i + r) % 2 == 0 then
    return g(weaveLight(x + 32, z + 20))
  end
  -- the dark squares carry one woven stripe
  local mid = math.floor((z0 + z1) / 2)
  if zz == mid then return warm((x + 32) % 4 == 0 and 176 or 170) end
  return g(weaveDark(x + 32, z + 20))
end

-- holes in the torn cloth, by model x/z: two of about 5 x 4 and one long rip up from the hem, threads left hanging
local RIP = {z0 = -6, xs = {-8,-8,-8,-9,-9,-8,-8,-9,-9,-9,-8,-8,-9,-9}, w = {1,1,2,2,2,2,3,3,2,3,3,3,4,4}}
local HOLES = {{x = 13, z = -1, thread = 15, len = 2}, {x = -18, z = 3, thread = -16, len = 3}}
local function hole(x, z)
  local k = z - RIP.z0 + 1
  if RIP.xs[k] then
    local lo = RIP.xs[k] - math.floor(RIP.w[k] / 2)
    if x >= lo and x < lo + RIP.w[k] then return true end
  end
  for _, h in ipairs(HOLES) do
    local i, j = x - h.x, z - h.z
    if i >= 0 and i < 5 and j >= 0 and j < 4 then
      local corner = (i == 0 and j == 0) or (i == 4 and j == 3)
      local thread = x == h.thread and j < h.len
      return not (corner or thread)
    end
  end
  return false
end
local function frayed(x, z)
  return hole(x - 1, z) or hole(x + 1, z) or hole(x, z - 1) or hole(x, z + 1)
end

local function clothImage(torn)
  local img = new(128)
  -- plan atlas: up faces at (0,0), down faces at (64,0) mirrored in z; model x -32..32, z -20..20
  for u = 0, 63 do
    for k = 0, 39 do
      local x, z = u - 32, k - 20
      local t = wing(x, z)
      if torn then
        if hole(x, z) then t = CLEAR elseif frayed(x, z) then t = warm(SEAM) end
      end
      img:drawPixel(u, k, t)
      img:drawPixel(64 + u, 39 - k, t)
    end
  end
  -- seam shade: the sides of the raised squares
  fill(img, 88, 40, 40, 48, function(x, y) return warm((x + y) % 4 == 0 and SEAM - 5 or SEAM) end)
  -- rolled leading edge: u = along the span, rows 0 front, 8 top, 16 back, 24 under
  fill(img, 0, 88, 64, 32, function(u, v)
    local face, row = math.floor(v / 8), v % 8
    local l = weaveLight(u, v) - 6
    if u % 8 == 0 then return warm(184) elseif u % 8 == 1 then l = 250 end
    if face == 1 and row == 0 then l = math.min(255, l + 8) end
    return g(l)
  end)
  -- the loose hem, u = model x + 32, v = how far behind the panel (0..3), a shade darker than the cloth
  fill(img, 0, 120, 64, 4, function(u, v)
    local x = u - 32
    local l = v == 3 and 194 or (v == 0 and 204 or 214)
    if v % 2 == 1 and (u + v) % 4 < 2 then l = l - 6 end
    if torn then
      -- the hem hangs loose: gaps where it has come away, the rest ragged
      if (x >= 6 and x <= 11) or (x >= -18 and x <= -13) then return CLEAR end
      if v == 0 and ((x >= -3 and x <= 2) or (x >= 20 and x <= 23)) then return CLEAR end
    end
    return g(l)
  end)
  return img
end

local whole, ragged = clothImage(false), clothImage(true)
save(whole, ART .. "/glider_cloth.aseprite", SRC .. "/cloth.png")
save(ragged, ART .. "/glider_cloth_torn.aseprite", RES .. "/textures/entity/glider_cloth_torn.png")
save(ragged, nil, SRC .. "/cloth_torn.png")

local frame = new(128)
local W = {hex("4a3320"), hex("62442a"), hex("7a5733"), hex("93703f"), hex("ab8a52")}
local GR = {{3,4,2,3,4,3,2,3},{3,4,2,3,3,3,2,3},{2,4,3,3,4,2,3,3},{3,3,3,2,4,3,3,2},{3,4,2,3,4,3,2,3},{4,3,2,3,3,4,2,3}}
fill(frame, 0, 40, 16, 48, function(x, y) return W[GR[(math.floor(y / 3) % 6) + 1][x % 8 + 1]] end)
local L = {hex("43271a"), hex("5a3522"), hex("73462c"), hex("8d5a37"), hex("a87347")}
fill(frame, 16, 40, 16, 48, function(x, y)
  if y % 4 == 1 and x % 2 == 0 then return hex("c99a62") end
  return L[((x * 3 + y * 5) % 11 == 0) and 4 or (((x + y * 3) % 7 == 0) and 2 or 3)]
end)
fill(frame, 48, 40, 8, 8, function(x, y) return hex("8a5a34") end)   -- stitch thread
save(frame, ART .. "/glider_frame.aseprite", SRC .. "/frame.png")

-- the rolled bundle (32 x 32, 1 texel per model unit) ------------------------
local SPIRAL = {"999999", "922229", "929929", "929299", "929999", "922222"}
local function bundleCloth(torn)
  local img = new(32)
  fill(img, 0, 0, 6, 6, function(x, y)
    local n = SPIRAL[y + 1]:sub(x + 1, x + 1)
    return g(n == "2" and 168 or (y >= 4 and 226 or 248))
  end)
  -- quilt squares round the roll: u along the roll (13), v round it
  local function side(x, y, rows, shade)
    local col = x < 4 and 1 or (x < 9 and 2 or 3)
    local row = y < rows / 2 and 1 or 2
    local seam = x == 3 or x == 8
    local l = seam and SEAM or (((col + row) % 2 == 0) and weaveLight(x, y) or weaveDark(x, y))
    if torn then
      local function gone(a, b) return (b >= 1 and b <= 4) and (a == 6 or (a == 5 and b >= 2) or (a == 7 and b <= 3)) end
      if gone(x, y) then return CLEAR end
      if gone(x - 1, y) or gone(x + 1, y) or gone(x, y - 1) or gone(x, y + 1) then l = 112 end
    end
    return g(l - shade)
  end
  fill(img, 0, 8, 13, 6, function(x, y) return side(x, y, 6, 0) end)
  fill(img, 0, 16, 13, 4, function(x, y) return side(x, y, 4, 0) end)
  if torn then
    fill(img, 0, 0, 6, 6, function(x, y)
      if (x == 5 and y >= 1 and y <= 3) or (x == 4 and y == 2) then return CLEAR end
    end)
    img:drawPixel(4, 1, g(160)); img:drawPixel(4, 3, g(160))
    -- a loose flap of cloth
    fill(img, 0, 22, 6, 2, function(x, y) return (x + y) % 3 ~= 2 and g(200 - y * 20) or CLEAR end)
  end
  return img
end
local bc, bt = bundleCloth(false), bundleCloth(true)
save(bc, ART .. "/glider_bundle_cloth.aseprite", RES .. "/textures/item/glider_bundle_cloth.png")
save(bt, ART .. "/glider_bundle_cloth_torn.aseprite", RES .. "/textures/item/glider_bundle_cloth_torn.png")
local bf = new(32)
fill(bf, 0, 0, 16, 8, function(x, y)          -- leather strap
  if y % 4 == 0 then return L[4] end
  return (x % 3 == 0) and L[2] or L[3]
end)
fill(bf, 0, 8, 16, 4, function(x, y)          -- wooden bar, grain along u
  local row = {4, 3, 2, 3}
  return W[(x % 7 == 3) and math.max(1, row[y + 1] - 1) or row[y + 1]]
end)
fill(bf, 16, 8, 4, 4, function(x, y) return W[(x == 1 or x == 2) and (y == 1 or y == 2) and 2 or 5] end)  -- end grain
save(bf, ART .. "/glider_bundle_frame.aseprite", RES .. "/textures/item/glider_bundle_frame.png")

-- the icon -------------------------------------------------------------------
-- a rolled quilt on the diagonal: spiral end bottom left, two straps, the bar poking out both ends
local disc = {"..oooo..", ".oaaaao.", "oaddddao", "oadaadbo", "oadadabo", "oadaaabo", ".obddbo.", "..oooo.."}
local V = {o = 104, a = 252, b = 232, c = 208, d = 164, e = 140}
local function icon(torn)
  local cloth, over = new(16), new(16)
  local function inBody(x, y) local d, t = x + y, x - y; return d >= 10 and d <= 20 and t <= 10 and t >= -7 end
  for y = 0, 15 do for x = 0, 15 do
    local d, t = x + y, x - y
    if inBody(x, y) then
      local k = "b"
      if d == 10 or d == 20 or t >= 9 then k = "o"
      elseif d <= 12 then k = "a" elseif d <= 15 then k = "b" elseif d <= 17 then k = "c" else k = "d" end
      -- quilt squares between the straps
      if k ~= "o" and (t == -2 or t == -1 or t == 4 or t == 5) and d >= 15 then k = "d" end
      if k ~= "o" and d == 15 then k = "c" end
      cloth:drawPixel(x, y, g(V[k]))
    end
  end end
  for j = 0, 7 do for i = 0, 7 do
    local k = disc[j + 1]:sub(i + 1, i + 1)
    if k ~= "." then cloth:drawPixel(i + 1, j + 7, g(V[k])) end
  end end
  -- straps: across the roll
  for y = 0, 15 do for x = 0, 15 do
    local d, t = x + y, x - y
    local onDisc = x >= 1 and x <= 8 and y >= 7 and y <= 14 and disc[y - 6]:sub(x, x) ~= "."
    if inBody(x, y) and not onDisc and (t == 1 or t == 2 or t == 7 or t == 8) then
      local c = d <= 12 and L[5] or (d <= 16 and L[4] or L[3])
      if d == 10 or d == 20 then c = L[1] elseif t == 2 or t == 8 then c = d <= 12 and L[4] or (d <= 16 and L[3] or L[2]) end
      over:drawPixel(x, y, c)
    end
  end end
  for _, p in ipairs({{13, 2, 4}, {14, 1, 5}, {14, 2, 2}, {15, 1, 2}, {13, 1, 4}, {15, 0, 4}, {1, 14, 3}, {0, 15, 2}, {1, 15, 1}, {0, 14, 4}, {2, 13, 3}}) do
    over:drawPixel(p[1], p[2], W[p[3]])
  end
  if torn then
    local gone = {{9, 7}, {9, 8}, {10, 8}, {10, 9}, {9, 9}, {11, 9}, {10, 7}, {11, 10}, {12, 8}}
    for _, p in ipairs(gone) do cloth:drawPixel(p[1], p[2], CLEAR) end
    for _, p in ipairs({{8, 7}, {8, 8}, {9, 6}, {10, 6}, {11, 8}, {12, 9}, {9, 10}, {10, 10}, {11, 11}, {8, 9}}) do cloth:drawPixel(p[1], p[2], g(112)) end
    -- a flap of cloth hanging loose
    for _, p in ipairs({{12, 9, 112}, {12, 10, 196}, {12, 11, 196}, {12, 12, 212}, {13, 12, 172}, {11, 13, 172}, {12, 13, 196}, {13, 13, 112}, {11, 14, 112}, {12, 14, 112}}) do
      cloth:drawPixel(p[1], p[2], g(p[3]))
    end
  end
  return cloth, over
end
local c0, c1 = icon(false)
-- black cloth swallows the spiral: fixed pixels one step lighter than the dyed black
local black = c1:clone()
for j = 1, 6 do for i = 1, 6 do
  local k = disc[j + 1]:sub(i + 1, i + 1)
  if k == "a" or k == "b" then black:drawPixel(i + 1, j + 7, hex("302f34")) end
end end
save(black, nil, RES .. "/textures/item/glider_overlay_black.png")
local t0 = icon(true)
local s = Sprite(16, 16, ColorMode.RGB)
s.layers[1].name = "cloth"; s.cels[1].image = c0
local f = s:newLayer(); f.name = "straps"; s:newCel(f, 1, c1, Point(0, 0))
local t = s:newLayer(); t.name = "torn cloth"; t.isVisible = false; s:newCel(t, 1, t0, Point(0, 0))
s:saveAs(ART .. "/glider_icon.aseprite")
s:close()
save(c0, nil, RES .. "/textures/item/glider.png")
save(c1, nil, RES .. "/textures/item/glider_overlay.png")
save(t0, nil, RES .. "/textures/item/glider_torn.png")
