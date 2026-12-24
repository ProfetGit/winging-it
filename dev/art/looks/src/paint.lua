-- Textures of the three glider looks. Run: aseprite -b --script-param look=a --script paint.lua
-- cloth_<look>: greyscale wool, multiplied by the dye colour in game. frame_<look>: everything that keeps its colours.
local look = app.params.look
local OUT = app.params.out
local S = 128
local pc = app.pixelColor
local function rgb(t) return pc.rgba(t[1], t[2], t[3], 255) end
local function hex(h) return pc.rgba(tonumber(h:sub(1,2),16), tonumber(h:sub(3,4),16), tonumber(h:sub(5,6),16), 255) end

local G = {134, 154, 172, 188, 202, 214, 224, 233, 241, 249}
local function grey(l) l = math.max(1, math.min(10, math.floor(l + 0.5))); local v = G[l]; return pc.rgba(v, v, v, 255) end
-- wool knit, the clumped weave of vanilla wool
local KNIT = {
  {0, 1, 0,-1, 0, 0, 1, 0}, {1, 1,-1, 0, 0,-1, 0, 0}, {0,-1, 0, 1, 1, 0, 0,-1}, {-1, 0, 0, 1, 0,-1, 0, 0},
  {0, 0,-1, 0,-1, 0, 1, 1}, {0, 1, 0, 0, 0, 1, 1,-1}, {1, 0, 0,-1, 1, 0,-1, 0}, {0,-1, 1, 0, 0, 0, 0, 0}}
local function knit(x, y) return KNIT[(y % 8) + 1][(x % 8) + 1] end

local function new() local i = Image(S, S, ColorMode.RGB); i:clear(); return i end
local cloth, frame = new(), new()

-- plan maps: model x -32..32, z -20..20. top at (0,0), bottom (mirrored in v) at (64,0).
local function plan(img, fn)
  for u = 0, 63 do
    local x = u - 32
    for k = 0, 39 do
      local z = k - 20
      local t = fn(x, z, true); if t then img:drawPixel(u, k, t) end
      local b = fn(x, z, false); if b then img:drawPixel(64 + u, 39 - k, b) end
    end
  end
end
local function fill(img, x0, y0, w, h, fn)
  for y = 0, h - 1 do for x = 0, w - 1 do local c = fn(x, y); if c then img:drawPixel(x0 + x, y0 + y, c) end end end
end

-- shared cloth materials ------------------------------------------------------
fill(cloth, 0, 40, 48, 48, function(x, y) return grey(8 + knit(x, y)) end)          -- light knit
fill(cloth, 88, 40, 40, 48, function(x, y) return grey(5 + knit(x + 3, y + 1)) end)  -- shade knit
fill(cloth, 48, 40, 40, 48, function(x, y) return grey(7 + knit(x + 5, y + 2)) end)  -- mid knit

local ROLLV = {[0] = {1, 0, -1, -2, 0, 0, 0, 0}}
-- rolled wool bands for the faces of a roll: along u = its length; rows 0-7 front, 8-15 top, 16-23 back, 24-31 under
local function rollface(u, v, base, period)
  local face, row = math.floor(v / 8), v % 8
  local l = base + knit(u, v)
  local d = u % period
  if d == 0 then l = l - 3 elseif d == 1 then l = l + 1 elseif d == period - 1 then l = l - 1 end
  if face == 1 and row < 2 then l = l + 1 end
  if face == 3 then l = l - 1 end
  return grey(l)
end

local seamsX = {}
if look == "a" then
  -- quilt squares: seams at the panel hinges and across the chord
  local cols = {{-25,-19},{-19,-12},{-12,-4},{-4,4},{4,12},{12,19},{19,25},{-27,-25},{25,27}}
  local function colof(x) for i, c in ipairs(cols) do if x >= c[1] and x < c[2] then return i, c end end end
  local function rowof(z) if z < -3 then return 1, -8, -4 elseif z < 2 then return 2, -2, 1 else return 3, 3, 8 end end
  plan(cloth, function(x, z, top)
    local i, c = colof(x); if not i then return grey(7 + knit(x, z)) end
    local r, z0, z1 = rowof(z)
    local light = ((i + r) % 2 == 0)
    local l = light and 9.5 or 3.8
    l = l + knit(x + 32 + i * 3, z + 20 + r * 5) * 0.9
    local x0, x1 = c[1] + 1, c[2] - 2
    if x >= x0 and x <= x1 and z >= z0 and z <= z1 then
      if x == x0 or z == z0 then l = l + 1 end
      if x == x1 or z == z1 then l = l - 1 end
    else l = 2 + knit(x, z) * 0.6 end
    return grey(l)
  end)
  fill(cloth, 0, 88, 64, 32, function(u, v) return rollface(u, v, 7, 4) end)
  -- chunky quilting stitches down every groove, both faces
  plan(frame, function(x, z, top)
    local i, c = colof(x); if not i then return nil end
    local onx = (x == c[1] or x == c[2] - 1) and math.abs(x + 0.5) < 25
    local onz = (z == -3 or z == 2)
    if onz and (x + 32) % 4 < 2 then return hex((x + 32) % 4 == 0 and "b98250" or "96633a") end
    if onx and not onz and (z + 20) % 4 < 2 then return hex((z + 20) % 4 == 0 and "b98250" or "96633a") end
    return nil
  end)
elseif look == "b" then
  fill(cloth, 0, 0, 128, 40, function(x, y) return grey(4 + knit(x, y)) end) -- core sheet under the feathers
  fill(cloth, 0, 88, 64, 32, function(u, v) return rollface(u, v, 7.4, 8) end)
  -- the rounded tips of the feather rows, a step darker than their row
  for k, base in ipairs({3, 2.6, 6}) do
    fill(cloth, 96, 88 + (k - 1) * 8, 8, 4, function(x, y) return grey(base + knit(x, y) * 0.5) end)
  end
elseif look == "c" then
  -- tartan picnic rug: broad bands, thin lines, darker where they cross
  local function band(v, p)
    local m = v % p
    if m < 4 then return 3 elseif m == 6 then return 2 end
    return 0
  end
  plan(cloth, function(x, z, top)
    local bx = band(math.floor(math.abs(x + 0.5)) + 4, 11)
    local bz = band(z + 9, 9)
    local l = 9.6 - (bx > 0 and (bx == 3 and 4 or 5) or 0) - (bz > 0 and (bz == 3 and 4 or 5) or 0)
    l = l + knit(x + 32, z + 20) * 0.6
    if (bx == 3 or bz == 3) and (x + z) % 2 == 0 then l = l + 0.8 end
    return grey(l)
  end)
  -- side rolls, along z (u = z + 32)
  fill(cloth, 64, 88, 64, 32, function(u, v)
    local z = u - 32
    local l = 8 + knit(u, v)
    local m = (z + 9) % 9
    if m < 4 then l = l - 4 elseif m == 6 then l = l - 5 end
    if math.floor(v / 8) == 3 then l = l - 1 end
    if v % 8 == 0 and math.floor(v / 8) ~= 3 then l = l + 1 end
    return grey(l)
  end)
  fill(cloth, 0, 88, 64, 32, function(u, v) return rollface(u, v, 7, 11) end)
end

-- the spiral of a rolled rug, seen end on: 6 x 6
local SPIRAL = {"99999999", "92222229", "92999929", "92922929", "92929929", "92922229", "92999999", "92222222"}
fill(cloth, 48, 120, 8, 8, function(x, y) local n = tonumber(SPIRAL[y + 1]:sub(x + 1, x + 1)); return grey(n == 2 and 3 or 9) end)

-- frame materials -------------------------------------------------------------
local W = {hex("4a3320"), hex("62442a"), hex("7a5733"), hex("93703f"), hex("ab8a52")}
local GR = {{3,4,2,3,4,3,2,3},{3,4,2,3,3,3,2,3},{2,4,3,3,4,2,3,3},{3,3,3,2,4,3,3,2},{3,4,2,3,4,3,2,3},{4,3,2,3,3,4,2,3}}
fill(frame, 0, 40, 16, 48, function(x, y) return W[GR[(math.floor(y / 3) % 6) + 1][x % 8 + 1]] end)
local L = {hex("43271a"), hex("5a3522"), hex("73462c"), hex("8d5a37"), hex("a87347")}
fill(frame, 16, 40, 16, 48, function(x, y)
  local l = 3 + (knit(x, y) > 0 and 1 or (knit(x, y) < 0 and -1 or 0))
  if y % 4 == 1 and x % 2 == 0 then return hex("c99a62") end
  return L[l]
end)
local R = {hex("6e5434"), hex("8f7044"), hex("ad8d58"), hex("c9aa72")}
fill(frame, 32, 40, 8, 48, function(x, y) return R[({4, 3, 2, 1})[((x + y) % 4) + 1]] end)
local I = {hex("5b5b60"), hex("8a8a90"), hex("b4b4ba"), hex("d6d6da")}
fill(frame, 40, 40, 8, 8, function(x, y) return I[({3, 4, 3, 2, 3, 2, 1, 2})[((x + 2 * y) % 8) + 1]] end)
-- wood end grain
fill(frame, 40, 48, 8, 8, function(x, y) local d = math.max(math.abs(x - 1), math.abs(y - 1)); return W[d == 0 and 2 or 4] end)

local function save(img, name)
  local s = Sprite(S, S, ColorMode.RGB)
  s.cels[1].image = img
  s.filename = OUT .. "/" .. name .. ".aseprite"
  s:saveAs(s.filename)
  s:saveCopyAs(OUT .. "/" .. name .. ".png")
  s:close()
end
save(cloth, "cloth_" .. look)
save(frame, "frame_" .. look)
