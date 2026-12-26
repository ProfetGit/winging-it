-- The wind thread: a hair, two rows in the middle and one towards both ends. The game draws
-- it along the way the air takes and only lengthens the even middle (client/WindLines).
-- Run: aseprite --batch --script dev/art/wind_line.lua   (from the mod folder)
local W, H = 96, 3
local WHITE, MID, SOFT = app.pixelColor.rgba(255, 255, 255, 255), app.pixelColor.rgba(222, 234, 246, 255), app.pixelColor.rgba(186, 208, 232, 255)
local spr = Sprite(W, H, ColorMode.RGB)
local img = Image(W, H, ColorMode.RGB)
for x = 0, W - 1 do
  img:drawPixel(x, 1, (x < 14 or x > 88) and MID or WHITE)
  if x > 24 and x < 80 then img:drawPixel(x, 2, SOFT) end
end
spr:newCel(spr.layers[1], 1, img, Point(0, 0))
img:saveAs("src/main/resources/assets/wingingit/textures/misc/wind_line.png")
spr:saveAs("dev/art/wind_line.aseprite")
