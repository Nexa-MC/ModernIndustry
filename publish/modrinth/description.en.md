![Modern Industry](https://raw.githubusercontent.com/Nexa-MC/ModernIndustry/main/publish/modrinth/banner.png)

# Modern Industry

**Modern Industry** is a foundation industry mod built around multiblock plants, real processes and production chains that have to be planned. Ores need to be crushed and floated before they go into a blast furnace; steam pressure, temperature and purity matter; power grids have voltage tiers, line losses, AC and DC, and generators that must be synchronized before you close the breaker.

![Blocks](https://raw.githubusercontent.com/Nexa-MC/ModernIndustry/main/docs/img/blocks.png)

## What's inside

**Multiblock plants.** Fixed, modular (1 to 16 segments) and combined structures that form in any facing, break when a member is removed and recover when repaired. Every plant shows its status and the reason it stopped. JEI shows a rotatable 3D build preview with a layer view and material list; the in-game manual can project the outline into the world.

**Metallurgy.** Jaw crusher, grinding and flotation, coke oven, blast furnace with hot-blast stove, converter, electric arc furnace, direct-reduction shaft furnace and a continuous casting and rolling line (ingots, plates, rods, wire, pipe). Copper-zinc smelter with acid plant and electrolysis, alumina refinery and aluminum pot lines, chromium and nickel, stainless and alloy steel, superalloy and investment casting. Furnace linings, rolls, electrodes and turbine blades wear out and are repaired by hand.

**Power.** Coal boilers, steam turbines with governors and overspeed trips, gas turbines with heat-recovery boilers (combined cycle), battery and flow-battery stations, superconducting cable. LV, MV, HV and EHV grids with substations, I²R line losses, breakers and overvoltage protection.

**AC/DC grids and synchronization.** Grids are AC or DC depending on their sources, and wiring the wrong kind has consequences. Rectifiers, inverters, DC generators, grid-forming inverters and HVDC converter stations. Before two live AC systems are joined, phase, frequency and voltage must match: use a synchroscope, a sync-check relay and generator protection, or pay for an unsynchronized closure. Rated frequency (50 or 60 Hz) is a world game rule.

![Synchroscope](https://raw.githubusercontent.com/Nexa-MC/ModernIndustry/main/docs/img/acdc_synchroscope.png)

**Chemistry and electronics.** Oil wells and reservoirs, a petrochemical plant (distillation and cracking), reactors with agitators, heating jackets, cooling coils and relief valves. Silicon refining, crystal pullers, cleanroom wafer lines, integrated circuits.

**Machining and assembly.** A machining center with lathe, mill, drill and grinder modules, and modular assembly lines with robots, welders and inspection stations.

**Control and logistics.** Sensors for temperature, pressure, level, flow, speed and inventory; a rule-based controller; a programmable controller with ladder logic, function blocks (timers, counters, PID, alarms) and sequential function charts; a factory controller with an order book; telemetry boards. Belts, sorters, robot arms, logistics hoppers, pipes and pumps.

![PLC](https://raw.githubusercontent.com/Nexa-MC/ModernIndustry/main/docs/img/plc_diagram.png)

**World generation.** Large ore deposits that span chunks, in three grades, and underground oil reservoirs found with a surveyor.

## Optional compatibility

- **Create, Mekanism, Immersive Engineering**: deep integration (shared materials and recipes, power coupler for Create stress, chemical interfaces for Mekanism).
- **Applied Energistics 2**: read-only inventory for sensors and PLCs.
- When you create a world you choose, per mod, **original values**, **Modern Industry balance** (default) or **custom**. The grid-tie converter is the only bridge between Modern Industry power and FE, and it is lossy.
- **JEI**, **Jade**, **Ponder** and **Patchouli** (in-game manual in English and Chinese) are supported.

None of these are required.

## For addon authors

The `mi-api` artifact (0.4.0) exposes ports, fluid state, inventory and reservation, PLC extension instructions, current types and more. See the repository README.

## Requirements

Minecraft 1.21.1, NeoForge 21.1.268 or newer. Install on both client and server.

## Links

- Source and issues: https://github.com/Nexa-MC/ModernIndustry
- Player manual: https://github.com/Nexa-MC/ModernIndustry/blob/main/docs/manual.en.md
