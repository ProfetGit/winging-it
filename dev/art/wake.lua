-- What a fast, low pass stirs up. Water: foam and a splash ring lying flat (16 pixels a block, grown from Finishing
-- Touches' swim.lua and splash.lua), spray thrown to the side (32 a block). Land: dust and torn blades (32 a block),
-- in greys the game tints with the ground. Hard pixels, no half see-through.
-- Flat sheets have two rows per shape: the white foam, then its rim, which the game gives a pale shade of the local water.
-- Upright sheets drift to the right; the game mirrors them.
-- Run: aseprite --batch --script dev/art/wake.lua   (from the mod folder)
local OUT, SRC = "src/main/resources/assets/wingingit/textures/misc/", "dev/art/"
local function rgb(r, g, b) return app.pixelColor.rgba(r, g, b, 255) end
local WHITE, PALE = rgb(255, 255, 255), rgb(222, 235, 246)
local SPRAY = {rgb(255, 255, 255), rgb(220, 238, 250), rgb(174, 211, 238), rgb(124, 174, 220)}
local DUST = {rgb(255, 255, 255), rgb(248, 247, 246), rgb(239, 238, 236), rgb(229, 227, 225)}
local BLADE = {rgb(255, 255, 255), rgb(228, 225, 220)}
local seed = 1
local function rnd() seed = (seed * 1103515245 + 12345) % 2147483648; return seed / 2147483648 end
local function clamp(x, a, b) return math.max(a, math.min(b, x)) end
local function smooth(t) t = clamp(t, 0, 1); return t * t * (3 - 2 * t) end

local function save(name, img)
  local spr = Sprite(img.width, img.height, ColorMode.RGB)
  spr.cels[1].image = img
  spr:saveCopyAs(OUT .. name .. ".png")
  spr:saveAs(SRC .. name .. ".aseprite")
  spr:close()
end

-- value noise on a lattice of its own per seed
local function noise(sd)
  local grid = {}
  local function at(i, j)
    local k = i * 4099 + j
    if not grid[k] then
      local h = math.sin(i * 127.1 + j * 311.7 + sd * 74.7) * 43758.5453
      grid[k] = h - math.floor(h)
    end
    return grid[k]
  end
  return function(x, y)
    local i, j = math.floor(x), math.floor(y)
    local u, v = smooth(x - i), smooth(y - j)
    return (at(i, j) * (1 - u) + at(i + 1, j) * u) * (1 - v) + (at(i, j + 1) * (1 - u) + at(i + 1, j + 1) * u) * v
  end
end

-- pixels with nothing beside them are confetti: gone, unless they belong to a drop drawn on purpose
local function strip(px, w, h, least)
  local seen, out = {}, {}
  for y = 0, h - 1 do for x = 0, w - 1 do
    local k = y * w + x
    if px[k] and not seen[k] then
      local group, stack = {}, {k}
      seen[k] = true
      while #stack > 0 do
        local q = table.remove(stack)
        group[#group + 1] = q
        local qx, qy = q % w, q // w
        for dy = -1, 1 do for dx = -1, 1 do
          local nx, ny = qx + dx, qy + dy
          local n = ny * w + nx
          if nx >= 0 and ny >= 0 and nx < w and ny < h and px[n] and not seen[n] then seen[n] = true; stack[#stack + 1] = n end
        end end
      end
      if #group >= least then for _, q in ipairs(group) do out[q] = px[q] end end
    end
  end end
  return out
end

-- ------------------------------------------------------------------ foam, flat
-- A torn scrap of it: whole for a moment, then holes open from inside and leave lace, then threads, then nothing.
do
  local N, F, S = 6, 16, 24
  local img = Image(S * F, S * N * 2, ColorMode.RGB)
  local C = S / 2
  for v = 0, N - 1 do
    seed = 41 + v * 29
    local rag, eat = noise(v * 5.3 + 2), noise(v * 7.7 + 40)
    local lumps, turn = {}, (rnd() - 0.5) * 0.9
    local n = 3 + v % 3
    for i = 1, n do                                  -- strung out along x, the way of the line it is part of
      local u = (i - 0.5) / n - 0.5
      lumps[i] = {x = math.cos(turn) * u * 8.5 + (rnd() - 0.5) * 1.6, y = math.sin(turn) * u * 8.5 + (rnd() - 0.5) * 1.6, r = 0.5 + rnd() * 0.9}
    end
    for f = 0, F - 1 do
      local t = f / (F - 1)
      local out, grow = 0.8 + 0.6 * (1 - (1 - t) ^ 2), 0.9 + 0.6 * (1 - (1 - t) ^ 2)
      local gone = 0.16 + 0.8 * smooth(t * 0.98)
      local px = {}
      for y = 0, S - 1 do for x = 0, S - 1 do
        local dx, dy, e = x + 0.5 - C, y + 0.5 - C, -9
        for _, l in ipairs(lumps) do e = math.max(e, l.r * grow - math.sqrt((dx - l.x * out) ^ 2 + (dy - l.y * out) ^ 2)) end
        e = e + (rag(x * 0.55, y * 0.55) - 0.42) * 2.6
        local hole = eat(dx / out * 0.62 + 20, dy / out * 0.62 + 20)
        if e > 0 and hole > gone * (e > 1 and 1 or 0.72) then
          px[y * S + x] = t > 0.62 and (hole - gone < 0.16) and 3 or t > 0.8 and 3 or (e < 0.55 or hole - gone < 0.05) and 3 or (hole - gone > 0.12) and 1 or 2
        end
      end end
      for k, tone in pairs(strip(px, S, S, t < 0.6 and 3 or 2)) do
        img:drawPixel(f * S + k % S, (v * 2 + (tone == 3 and 1 or 0)) * S + k // S, tone == 2 and PALE or WHITE)
      end
    end
  end
  save("foam", img)
end

-- ------------------------------------------------------------------ the ring where you touch the water, flat
-- Torn foam that runs outwards, open in the middle from the first picture on: a filled one looks like a plate.
do
  local N, F, S = 2, 16, 64
  local img = Image(S * F, S * N * 2, ColorMode.RGB)
  seed = 61
  local C = S / 2
  for v = 0, N - 1 do
    local reach, lobes, phase = 27, {}, rnd() * 6.28
    for i = 1, 7 do lobes[i] = {a = rnd() * 6.28, k = math.floor(1 + rnd() * 3), w = rnd() * 0.05} end
    local gaps, drops, bubbles = {}, {}, {}
    for i = 1, 9 do gaps[i] = {a = rnd() * 6.28, w = 0.12 + rnd() * 0.25, k = rnd()} end
    for i = 1, 22 do drops[i] = {a = rnd() * 6.28, d = 0.7 + rnd() * 0.32, land = 0.12 + rnd() * 0.45, r = rnd() < 0.3 and 1.2 or 0.6} end
    for i = 1, 10 do bubbles[i] = {a = rnd() * 6.28, d = rnd() ^ 0.7 * 0.55, r = 0.8 + rnd() * 1.4, k = rnd()} end
    local rag, eat = noise(71 + v * 9), noise(93 + v * 9)
    for f = 0, F - 1 do
      local t = f / (F - 1)
      local R = 6 + (reach - 3) * (1 - (1 - t) ^ 3.2)
      local band, open = 2.6 * (1 - 0.6 * t) + 0.5, math.min(1, 0.4 + t * 1.4)
      for y = 0, S - 1 do for x = 0, S - 1 do
        local dx, dy = x + 0.5 - C, y + 0.5 - C
        local d, a = math.sqrt(dx * dx + dy * dy), math.atan(dy, dx)
        local c
        local w = 1
        for _, l in ipairs(lobes) do w = w + l.w * math.cos(l.k * (a + phase) + l.a) end
        -- the rag goes with the ring, so it runs out in one piece
        local px, py = math.cos(a) * 4.2, math.sin(a) * 4.2
        local e = band - math.abs(d - R * w + (rag(px + 20, py + 20) - 0.5) * 5) + (eat(x * 0.6 + 40, y * 0.6 + 40) - 0.5) * 1.8
        if e > 0 then
          local torn = eat(px * 1.1 + d * 0.3, py * 1.1 + 60) < 0.16 + 0.34 * t
          for _, g in ipairs(gaps) do
            if g.k < open and math.abs((a - g.a + math.pi) % (2 * math.pi) - math.pi) < g.w * open then torn = true end
          end
          if not torn then
            if t < 0.35 then c = e > band * 0.45 and 1 or 2 elseif t < 0.7 then c = e > band * 0.55 and 2 or 3 else c = 3 end
          elseif e > band * 0.7 and t < 0.5 then c = 3 end
        end
        for _, p in ipairs(drops) do
          local age = t - p.land
          if age >= 0 and age < 0.4 then
            local qd = math.sqrt((dx - math.cos(p.a) * p.d * (reach + 3)) ^ 2 + (dy - math.sin(p.a) * p.d * (reach + 3)) ^ 2)
            if age < 0.1 then if qd < p.r + 0.2 then c = 1 end
            elseif qd < p.r + 0.9 + age * 3 and qd > p.r + age * 3 - 0.1 then c = age < 0.25 and 2 or 3 end
          end
        end
        for _, b in ipairs(bubbles) do
          if t > 0.3 and b.k > (t - 0.3) / 0.7 then
            local qd = math.sqrt((dx - math.cos(b.a) * b.d * reach) ^ 2 + (dy - math.sin(b.a) * b.d * reach) ^ 2)
            if qd < b.r + 0.5 and qd > b.r - 0.6 then c = t < 0.6 and 2 or 3 end
          end
        end
        if c and d < C - 0.5 then
          if c == 3 then img:drawPixel(f * S + x, (v * 2 + 1) * S + y, WHITE) else img:drawPixel(f * S + x, v * 2 * S + y, c == 1 and WHITE or PALE) end
        end
      end end
    end
  end
  save("splash", img)
end

-- ------------------------------------------------------------------ spray: a sheet of water flung up and to the right
-- Every point left the water at its own moment and angle and falls by its weight. The sheet is whole at first, opens
-- into a fan with a thick lip, tears from its foot along the way it flies, and ends as a handful of drops.
local function spray(name, N, F, W, H, high, foot, sd)
  local img = Image(W * F, H * N, ColorMode.RGB)
  local V, g = 4 * high, 8 * high                 -- up and down again in one unit of time
  for v = 0, N - 1 do
    seed = sd + v * 17
    local tear, edge = noise(sd + v * 3.1), noise(sd + 50 + v * 1.7)
    local drops = {}
    for i = 1, 6 do drops[i] = {s = 0.1 + 0.8 * (i - 0.5 + (rnd() - 0.5) * 0.8) / 6, v = 1 + rnd() * 0.16, big = rnd() < 0.5, off = rnd()} end
    local function fly(s, age, k)                   -- s 0: low and far out, 1: steep and near
      local angle = math.rad(24 + 50 * s)
      return 1 + foot * (1 - s) * 0.6 + V * 0.62 * math.cos(angle) * k * age, V * math.sin(angle) * k * age - g / 2 * age * age
    end
    for f = 0, F - 1 do
      local t = f / (F - 1)
      local T = 0.12 + 0.9 * t ^ 0.9
      local px = {}
      local torn = 1.05 * smooth((t - 0.12) / 0.6)
      for si = 0, 140 do
        local s = si / 140
        local lip = 0.84 + 0.3 * edge(s * 3.2, 0)       -- the front runs uneven, in a few broad lobes
        local long = 0.13 + 0.24 * math.min(1, t * 2)   -- how much of it hangs behind the front
        for ei = 0, 60 do
          local e = ei / 60                         -- 0 at the front, 1 at the tail
          local age = T * lip - e * long
          if age > 0 then
            local hole = tear(s * 6.5 + 3, (T - age) * 5 + t * 0.5) * 0.75 + tear(s * 13, (T - age) * 12) * 0.25
            local bar = torn * (0.8 + 0.5 * e)
            if hole > bar then
              local x, y = fly(s, age, 1)
              local ix, iy = math.floor(x), H - 1 - math.floor(y)
              if ix >= 0 and ix < W and iy >= 0 and iy < H and y >= 0 then
                local tone = e < 0.3 and 1 or e < 0.62 and 2 or 3
                if hole < bar + 0.05 and tone > 1 then tone = tone + 1 end
                if s < 0.14 and e > 0.12 then tone = tone + 1 end
                local k = iy * W + ix
                if not px[k] or tone < px[k] then px[k] = tone end
              end
            end
          end
        end
      end
      px = strip(px, W, H, 6)
      -- drops that got away from the front
      for _, d in ipairs(drops) do
        local x, y = fly(d.s, T, d.v)
        if t > 0.2 + d.off * 0.2 and y >= 0 then
          local ix, iy = math.floor(x), H - 1 - math.floor(y)
          local big = d.big and t < 0.75
          for dy = 0, big and 1 or 0 do for dx = 0, 1 do
            local qx, qy = ix + dx, iy + dy
            if qx >= 0 and qx < W and qy >= 0 and qy < H then px[qy * W + qx] = dy == 0 and 1 or 3 end
          end end
        end
      end
      for k, tone in pairs(px) do img:drawPixel(f * W + k % W, v * H + k // W, SPRAY[math.min(4, tone)]) end
    end
  end
  save(name, img)
end
spray("spray", 3, 12, 32, 20, 15, 8, 7)
spray("spray_big", 3, 14, 60, 36, 28, 16, 23)

-- ------------------------------------------------------------------ dust: a low roll of it, blown to the right
-- Never a heap: torn into streaks from the first picture on, its shades close together, thinnest at the ground so it
-- has no edge there, with a few grains flying ahead of it.
local function dust(name, N, F, W, H, sd)
  local img = Image(W * F, H * N, ColorMode.RGB)
  for v = 0, N - 1 do
    seed = sd + v * 13
    local rag, eat, fine = noise(sd + v * 2.3), noise(sd + 90 + v * 4.1), noise(sd + 140 + v * 3.3)
    local L = {}
    local grains = {}
    for i = 1, 7 do grains[i] = {x = 0.25 + rnd() * 0.45, y = 0.2 + rnd() * 0.35, vx = 0.2 + rnd() * 0.25, vy = 0.25 + rnd() * 0.5, from = rnd() * 0.2, to = 0.45 + rnd() * 0.4, two = rnd() < 0.5} end
    for i = 1, 7 do
      local u = (i - 1) / 6
      L[i] = {x = u + (rnd() - 0.5) * 0.12, y = 0.08 + 0.3 * math.sin(math.pi * (0.05 + 0.75 * u)) * (0.5 + rnd() * 0.6), r = 0.11 + 0.12 * math.sin(math.pi * (0.12 + 0.72 * u)) + rnd() * 0.05}
    end
    for f = 0, F - 1 do
      local t = f / (F - 1)
      local out, grow = 1 - (1 - t) ^ 2.4, 0.62 + 0.5 * (1 - (1 - t) ^ 3)
      local px, field = {}, {}
      for y = 0, H - 1 do for x = 0, W - 1 do
        local best = -9
        for _, l in ipairs(L) do
          local lx, ly = W * (0.1 + l.x * (0.4 + 0.4 * out)), H * l.y * (0.5 + 1.1 * out)
          best = math.max(best, l.r * H * 1.15 * grow - math.sqrt(((x + 0.5 - lx) * 0.8) ^ 2 + ((y + 0.5 - ly) * 1.25) ^ 2))
        end
        field[y * W + x] = best + (rag(x * 0.3 - t * 2, y * 0.42) - 0.5) * 3.4 + (fine(x * 0.8, y * 0.8) - 0.5) * 1.5
      end end
      for y = 0, H - 1 do for x = 0, W - 1 do
        local e = field[y * W + x]
        -- streaks lie along the way it is blown
        local hole = eat(x * 0.15 - t * 1.6, y * 0.44) * 0.62 + fine(x * 0.42 - t, y * 0.6 + 7) * 0.38
        local gone = 0.33 + 0.44 * smooth(t * 1.1) + 0.24 * math.max(0, 1 - y / 4) + 0.14 * (1 - x / W) * t
        if e > 0 and hole > gone then
          local up = y < H - 1 and field[(y + 1) * W + x] or -1
          local dn = y > 0 and field[(y - 1) * W + x] or e
          local lit = (dn - up) * 0.42 + (y / H - 0.26) * 1.1
          local tone = lit > 0.45 and 1 or lit > -0.05 and 2 or lit > -0.6 and 3 or 4
          if hole < gone + 0.05 then tone = math.min(4, tone + 1) end
          px[(H - 1 - y) * W + x] = tone
        end
      end end
      px = strip(px, W, H, t > 0.7 and 3 or 5)
      for _, g in ipairs(grains) do
        if t > g.from and t < g.to then
          local a = t - g.from
          local ix, iy = math.floor(W * (g.x + g.vx * a * 1.6)), H - 1 - math.floor(H * (g.y + g.vy * a * 1.6 - a * a * 0.7))
          for dx = 0, g.two and 1 or 0 do if ix + dx < W and iy >= 0 and iy < H then px[iy * W + ix + dx] = 1 end end
        end
      end
      for k, tone in pairs(px) do img:drawPixel(f * W + k % W, v * H + k // W, DUST[tone]) end
    end
  end
  save(name, img)
end
dust("dust", 4, 12, 30, 16, 5)
dust("dust_big", 3, 14, 46, 24, 31)

-- ------------------------------------------------------------------ torn blades and leaves, turning over as they fly
do
  local N, F, S = 4, 8, 10
  local img = Image(S * F, S * N, ColorMode.RGB)
  local LONG, BEND, WIDE = {4.0, 3.0, 3.5, 2.4}, {0.9, -0.7, 0.4, 0}, {1.05, 0.95, 0.85, 1.4}
  for v = 0, N - 1 do for f = 0, F - 1 do
    local a = f / F * math.pi * 2 + v * 0.7
    -- turning over: it is seen from its edge twice a round
    local ca, sa, flat = math.cos(a), math.sin(a), 0.45 + 0.55 * math.abs(math.cos(a * 1 + 0.6))
    for y = 0, S - 1 do for x = 0, S - 1 do
      local dx, dy = x + 0.5 - S / 2, y + 0.5 - S / 2
      local u, w = dx * ca + dy * sa, -dx * sa + dy * ca
      u = u / (0.7 + 0.3 * flat)
      local mid = BEND[v + 1] * (1 - (u / LONG[v + 1]) ^ 2) - BEND[v + 1] * 0.5
      local half = WIDE[v + 1] * math.max(0, 1 - (math.abs(u) / LONG[v + 1]) ^ 1.6) * (v == 3 and flat or 1) + 0.14
      if math.abs(u) < LONG[v + 1] and math.abs(w - mid) < half then
        img:drawPixel(f * S + x, v * S + y, (w - mid) * (ca >= 0 and 1 or -1) < 0.05 and BLADE[1] or BLADE[2])
      end
    end end
  end end
  save("blades", img)
end
print("ok")
