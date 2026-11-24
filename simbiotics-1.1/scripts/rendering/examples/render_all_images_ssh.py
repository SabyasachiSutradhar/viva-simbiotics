import subprocess
import os
import errno   
import sys
import commands

sys.path.insert(0, 'scripts/analysis/')
sys.path.insert(0, 'scripts/rendering/')
from machine import * 
from file_grabber import * 
from formatter import *	
from render import *	
			

#root_directory = "/home/jonny/project/biofilm/results/"
#root_directory = "/home/b0343098/simbiotics/results/gro/coop/rerun/"
root_directory = "/home/b0343098/simbiotics/results/form_alpha_rerun2018_repeat/"


machine = Machine()
machine.addCriteria("deg10p0_dif1p0")
machine.addDataCriteria("geometry_image")
machine.addParameter("deg", "deg")
machine.addParameter("dif", "dif")
machine.setFormatter(FormatterRenderer())
		
renderer = Renderer(machine)
#renderer.loadFiles(root_directory)
#renderer.printSortedResults()
#renderer.renderAllLastImages()
#renderer.renderAllVideos(1, 0)
renderer.loadFilesFromSSH("hpc", root_directory)
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/gro/coop/rerun/")
renderer.renderAllImagesSSH("hpc", "FORM_BaseModel_deg10p0_dif1p0", "/home/jonny/tools/testdata/form_alpha_rerun2017_repeat/")
