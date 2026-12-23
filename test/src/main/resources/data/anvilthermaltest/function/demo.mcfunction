function anvilthermaltest:kit
setblock ~-2 ~ ~3 anvilthermaltest:heater keep
setblock ~-2 ~1 ~3 anvilthermaltest:tungsten_block keep
setblock ~2 ~ ~3 anvilthermaltest:heliostat keep
setblock ~2 ~3 ~3 anvilthermaltest:tungsten_block keep
setblock ~6 ~ ~3 anvilthermaltest:heat_collector keep
setblock ~6 ~ ~1 minecraft:magma_block keep
setblock ~ ~1 ~3 anvilthermaltest:blue_hot_tungsten_block{duration:2400} keep
