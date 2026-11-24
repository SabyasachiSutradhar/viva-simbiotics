import sys
from machine import Machine
from processor import *
from formatter import *
from writer import *

#root_directory = "/home/b0343098/VER/results/VER/radial_diffuse_full_final/"
#root_directory = "/home/jonny/tools/testdata/parameter_test/"
root_directory = "/home/b0343098/simbiotics/results/form_alpha_rerun2018_repeat/"
input_directory = None

if len(sys.argv) > 1:
	input_directory = sys.argv[1]

if input_directory :
	root_directory = input_directory

machine = Machine()
machine.setWorldSize(50, 1, 50)
machine.addCriteria("BaseModel")
machine.addDataCriteria("gfp_intracellular")
machine.setProcessor(ProcessorFORMWindow())
machine.setFormatter(FormatterFORMWindow())
machine.setWriter(WriterFORMWindow())
machine.addParameter("deg", "deg")
machine.addParameter("dif", "dif")
#machine.setSortingParameter("dif_rate")
machine.setRootDirectory(root_directory)
machine.bufferDirectories()
machine.loadAllResults()
machine.save("lol.csv")



