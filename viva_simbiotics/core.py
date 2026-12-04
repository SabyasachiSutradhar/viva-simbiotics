"""build_core() - a process-bigraph core with viva-simbiotics' processes registered.

Composites refer to processes by address (``local:SimbioticsProcess``). The
core is the registry that resolves those addresses to Python classes.
Editable-installed workspace processes are not auto-discovered, so we
register them explicitly (same pattern as viva-biofilm).
"""
import process_bigraph as pb

from viva_simbiotics.processes.mixing_controller import MixingController
from viva_simbiotics.processes.monod_kinetics import MonodKinetics
from viva_simbiotics.processes.nutrient_diffusion import NutrientDiffusion
from viva_simbiotics.processes.plate_nutrient_eps import PlateNutrientEPS
from viva_simbiotics.processes.simbiotics_process import SimbioticsProcess
from viva_simbiotics.processes.whole_cell_bridge import WholeCellBridge


def build_core():
    core = pb.allocate_core()
    core.register_link("SimbioticsProcess", SimbioticsProcess)
    core.register_link("MixingController", MixingController)
    core.register_link("MonodKinetics", MonodKinetics)
    core.register_link("NutrientDiffusion", NutrientDiffusion)
    core.register_link("WholeCellBridge", WholeCellBridge)
    core.register_link("PlateNutrientEPS", PlateNutrientEPS)
    return core
