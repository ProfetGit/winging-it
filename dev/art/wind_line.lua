-- The wind strokes: one drawn line each, thin at the tail, full towards the front, its tip hooked up like a breath of
-- air. Four frames of the same line rippling, stacked in one picture (client/WindLines picks the row).
-- Run: aseprite --batch --script dev/art/wind_line.lua   (from the mod folder)
local OUT = "src/main/resources/assets/wingingit/textures/misc/"
local WHITE, SOFT = app.pixelColor.rgba(255, 255, 255, 255), app.pixelColor.rgba(143, 180, 220, 255)
local H, FRAMES = 9, 4
-- the front: '#' white, '+' the shaded underside; its left edge joins the line at row 6 (four rows thick)
local TIP = {
  "...........",
  "....####...",
  "...##..##..",
  "........##.",
  "........##.",
  "#########+.",
  "########++.",
  "#######+...",
  "++++++.....",
}
local function stroke(name, w)
  local spr = Sprite(w, H, ColorMode.RGB)
  for f = 2, FRAMES do spr:newEmptyFrame() end
  local sheet = Image(w, H * FRAMES, ColorMode.RGB)
  for f = 1, FRAMES do
    local img = Image(w, H, ColorMode.RGB)
    local body = w - 11
    for x = 0, body - 1 do
      local k = x / body
      -- a lazy wave that runs down the line, calmer towards the front where it meets the tip
      local y = 5 + math.floor(1.5 * (1 - k) * math.sin(x / 13 - (f - 1) * math.pi / 2) + 0.5)
      local thick = k < 0.16 and 1 or k < 0.42 and 2 or k < 0.72 and 3 or 4
      for t = 0, thick - 1 do
        local c = (t == thick - 1 and thick > 1) and SOFT or WHITE
        local yy = y + t
        if yy < H then img:drawPixel(x, yy, c) end
      end
    end
    for y = 1, H do
      for x = 1, 11 do
        local ch = TIP[y]:sub(x, x)
        if ch == "#" then img:drawPixel(body + x - 1, y - 1, WHITE) elseif ch == "+" then img:drawPixel(body + x - 1, y - 1, SOFT) end
      end
    end
    spr:newCel(spr.layers[1], f, img, Point(0, 0))
    sheet:drawImage(img, Point(0, (f - 1) * H))
  end
  sheet:saveAs(OUT .. name .. ".png")
  spr:saveAs("dev/art/" .. name .. ".aseprite")
end
stroke("wind_line", 96)
stroke("wind_line_short", 48)
