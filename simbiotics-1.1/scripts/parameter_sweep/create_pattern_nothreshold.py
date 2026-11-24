import subprocess
import os
import errno   
from formulate import *

generator = ParameterGenerator()
generator.setModelName("FORM_PatternModel")
generator.setFilePath("data/")
generator.setResults("results/pattern_nothreshold_grid_fine/")
generator.setModelPath("simbiotics.library.models.pulse_generator.july.pulse.formation.core")
generator.setConfig("configs/noGUIorSBML.json")

generator.resolveFile()

#degradation_rate_sweep = ParameterSweeper("degradation_rate", "deg", "[10.0]", 1.0)
#diffusion_rate_sweep = ParameterSweeper("diffusion_rate", "dif", "[0.1]", 1)
ki_sweep = ParameterSweeper("ki", "ki", "[1e-16,1e-17,1e-18,1e-19,1e-20,1e-21]", 1)
km_sweep = ParameterSweeper("km", "km", "[1e-16,1e-17,1e-18,1e-19,1e-20,1e-21]", 1)

#generator.setRootParameter(degradation_rate_sweep)
#generator.setRootParameter(diffusion_rate_sweep)
#diffusion_rate_sweep.addChild(degradation_rate_sweep)
#degradation_rate_sweep.addChild(ki_sweep)
generator.setRootParameter(ki_sweep)
ki_sweep.addChild(km_sweep)

launcher = LaunchHPC()

generator.createParameterFiles()
generator.runAllSimulations(launcher)
