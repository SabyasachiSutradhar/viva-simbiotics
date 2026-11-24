import subprocess
import os
import errno   
from formulate import *

generator = ParameterGenerator()
generator.setModelName("CM4_2Colonies")
generator.setFilePath("data/")
generator.setResults("results/cm4/test2_same_initial_more_partitions/")
generator.setModelPath("simbiotics.library.models.casestudies.cellmodeller4")
generator.setConfig("configs/noGUIorSBML.json")

generator.resolveFile()

length_sweep = ParameterSweeper("length", "len", "[1.0,1.5,2.0,2.5,3.0]", 1.0)
friction_sweep = ParameterSweeper("friction_constant", "fr", "[0.01,0.05,0.1,0.5,1.0]", 1)
generator.setRootParameter(length_sweep)
length_sweep.addChild(friction_sweep)

launcher = LaunchHPC()

generator.createParameterFiles()
generator.runAllSimulations(launcher)
