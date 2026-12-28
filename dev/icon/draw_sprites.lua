-- Winging It icon and banner art drawn in Aseprite: the rising wind strokes (frame sheets), the banner sky and cliff, the
-- lettering. One cell of these = one texel of the rendered glider, so everything sits on one pixel grid.
--   aseprite -b --script dev/icon/draw_sprites.lua
dofile("/home/emppu/Projects/Minecraft Datapacks/.claude/skills/pack-icon-animation/assets/pixel_art.lua")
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

-- wind strokes ------------------------------------------------------------------------------------------------------
-- a hand-drawn breath of air: straight up, then curling over outwards. Drawn by moving a pen along the path, so the
-- head grows while the tail lets go. FRAMES pictures side by side in one sheet.
local FRAMES = 24
local function path(points)
  local out, last = {}, nil
  for i = 1, #points - 1 do
    local a, b = points[i], points[i + 1]
    local n = math.max(math.abs(b[1] - a[1]), math.abs(b[2] - a[2]))
    for s = 0, n do
      local x = math.floor(a[1] + (b[1] - a[1]) * s / n + 0.5)
      local y = math.floor(a[2] + (b[2] - a[2]) * s / n + 0.5)
      if not last or last[1] ~= x or last[2] ~= y then
        last = { x, y }
        out[#out + 1] = last
      end
    end
  end
  return out
end

local function stroke(name, w, h, points, tail)
  local p = path(points)
  local sheet = Image(w * FRAMES, h, ColorMode.RGB)
  local WHITE, SOFT = col("#FFFFFF"), col("#A9D2F5")
  for f = 0, FRAMES - 1 do
    local head = math.floor((#p + tail) * (f + 1) / (FRAMES + 1) + 0.5)
    local from, to = math.max(1, head - tail + 1), math.min(#p, head)
    local img = Image(w, h, ColorMode.RGB)
    local function dot(x, y, c)
      if x >= 0 and y >= 0 and x < w and y < h then img:drawPixel(x, y, c) end
    end
    -- never a crumb: a stroke shorter than this is not drawn at all
    if to - from >= 5 then
      -- two pixels thick towards the head, one at the tail; the soft edge goes first so the white stays on top
      for pass = 1, 2 do
        for i = from, to do
          local k = (i - from) / (to - from)
          local a, b = p[math.max(1, i - 1)], p[math.min(#p, i + 1)]
          local upright = math.abs(b[2] - a[2]) >= math.abs(b[1] - a[1])
          local ox, oy = upright and 1 or 0, upright and 0 or 1
          local x, y = p[i][1], p[i][2]
          if pass == 1 then
            if i == to then elseif k > 0.45 then dot(x + 2 * ox, y + 2 * oy, SOFT) elseif k > 0.15 then dot(x + ox, y + oy, SOFT) end
          else
            dot(x, y, k < 0.15 and SOFT or WHITE)
            if k > 0.45 and i < to then dot(x + ox, y + oy, WHITE) end
          end
        end
      end
    end
    sheet:drawImage(img, Point(f * w, 0))
  end
  save(sheet, name)
  print(name .. " " .. #p .. " px, " .. w .. "x" .. h)
end

-- curl to the left (the right-hand strokes are these mirrored)
stroke("stroke_long", 16, 30, {
  { 12, 29 }, { 12, 23 }, { 11, 19 }, { 11, 13 }, { 12, 10 }, { 12, 6 }, { 11, 3 }, { 9, 1 }, { 5, 1 }, { 2, 3 }, { 1, 5 },
  { 1, 7 }, { 3, 9 }, { 5, 9 }, { 6, 8 } }, 32)
stroke("stroke_short", 12, 20, {
  { 9, 19 }, { 9, 15 }, { 8, 12 }, { 8, 8 }, { 9, 5 }, { 8, 2 }, { 6, 1 }, { 4, 1 }, { 2, 2 }, { 1, 4 }, { 2, 6 }, { 4, 6 } }, 21)

-- banner sky, far hills and the cliff the pilot jumped from -------------------------------------------------------
do
  local W, H = 192, 64
  local img = Image(W, H, ColorMode.RGB)
  local function rect(x0, y0, x1, y1, c)
    for y = math.max(0, y0), math.min(H - 1, y1) do
      for x = math.max(0, x0), math.min(W - 1, x1) do img:drawPixel(x, y, c) end
    end
  end
  rect(0, 0, W - 1, H - 1, col("#4E9BDB"))

  local function cloud(x, y)
    local white, soft = col("#DCEEFB"), col("#B0D4F2")
    rect(x + 3, y, x + 6, y, white)
    rect(x + 1, y + 1, x + 8, y + 1, white)
    rect(x, y + 2, x + 10, y + 2, white)
    rect(x + 1, y + 3, x + 9, y + 3, soft)
  end
  cloud(6, 5)
  cloud(94, 4)
  cloud(177, 9)

  -- two rows of far hills, stepped like a world seen from high up
  local function ridge(tops, c, lip)
    for x = 0, W - 1 do
      local i = 1
      while tops[i + 1] and tops[i + 1][1] <= x do i = i + 1 end
      local y = tops[i][2]
      rect(x, y, x, H - 1, c)
      img:drawPixel(x, y, lip)
    end
  end
  ridge({ { 0, 55 }, { 9, 54 }, { 15, 53 }, { 27, 54 }, { 34, 56 }, { 52, 57 }, { 66, 55 }, { 72, 53 }, { 79, 52 }, { 90, 53 },
    { 97, 55 }, { 108, 57 }, { 121, 55 }, { 127, 52 }, { 133, 50 }, { 143, 51 }, { 149, 53 }, { 160, 55 } }, col("#5C93BE"), col("#7BB0D6"))
  ridge({ { 0, 59 }, { 13, 58 }, { 30, 60 }, { 47, 61 }, { 63, 60 }, { 86, 59 }, { 101, 60 }, { 117, 61 }, { 131, 59 },
    { 146, 60 }, { 158, 61 } }, col("#4A7F86"), col("#64A08F"))

  -- the cliff: grass over dirt over stone, its lip reaching out over the drop
  local G1, G2, G3 = col("#8BD05A"), col("#5FAE45"), col("#3F8437")
  local D1, D2 = col("#8A5A3A"), col("#6B4230")
  local S1, S2, S3, S4 = col("#9EA1AC"), col("#797C94"), col("#5A5A77"), col("#3E3D56")
  -- left edge of the rock per row: the grass lip overhangs, the face steps back in under it
  local face = { { 36, 167 }, { 40, 170 }, { 45, 173 }, { 50, 171 }, { 55, 174 }, { 60, 172 } }
  math.randomseed(7)
  local blotch = {}
  for n = 1, 70 do blotch[#blotch + 1] = { math.random(166, 191), math.random(42, 63), math.random(2, 4), math.random(1, 2) == 1 and S1 or S3 } end
  local function ground(x) return x >= 182 and 32 or x >= 174 and 34 or 36 end
  for x = 167, W - 1 do
    local edge = 167
    for yy = ground(x), H - 1 do
      for _, s in ipairs(face) do if yy >= s[1] then edge = s[2] end end
      if x >= edge then
        local d = yy - ground(x)
        local c
        if d == 0 then c = G1
        elseif d <= 2 then c = G2
        elseif d == 3 then c = ((x % 5 == 1) or (x % 7 == 3)) and G3 or D1
        elseif d <= 7 then c = ((x * 7 + yy * 3) % 11 < 2) and D2 or D1
        else
          c = S2
          for _, b in ipairs(blotch) do
            if yy == b[2] and x >= b[1] and x < b[1] + b[3] then c = b[4] end
          end
          if d == 8 then c = S3 end
          if x == edge then c = S4 elseif x == edge + 1 then c = S1 end
        end
        img:drawPixel(x, yy, c)
      end
    end
  end
  -- spruces on the top of the cliff
  local L1, L2, T = col("#3F8437"), col("#2B5E33"), col("#4A2F22")
  local function spruce(cx, base, rows)
    rect(cx, base - 2, cx + 1, base, T)
    local y = base - 3
    for i, half in ipairs(rows) do
      rect(cx - half, y, cx + 1 + half, y, L2)
      rect(cx - half, y, cx, y, L1)
      y = y - 1
    end
  end
  spruce(184, 31, { 4, 3, 2, 3, 2, 1, 2, 1, 1, 0, 0 })
  spruce(177, 33, { 2, 1, 1, 0, 0 })
  save(img, "banner_bg")
end

-- lettering ---------------------------------------------------------------------------------------------------------
local CREAM = { "#FFFFFF", "#FFF7E3", "#FFF7E3", "#FFF7E3", "#F2E2C0", "#F2E2C0", "#F2E2C0", "#DDBE8C", "#DDBE8C", "#DDBE8C" }
PA.title_sprite(OUT .. "banner_title", "WINGING IT", { bands = CREAM, extrude = { "#9C6D35", "#6B4522" }, outline = "#1B1D36" })
PA.label_sprite(OUT .. "banner_tagline", "JUMP OFF AND GLIDE.", function(i) return i > 5 and "#FFE9B8" or "#FFFFFF" end, "#1B1D36")
