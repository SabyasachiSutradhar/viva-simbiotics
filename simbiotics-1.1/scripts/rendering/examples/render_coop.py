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
			
camera_properties = {}
camera_properties["pos_x"] = -200
camera_properties["pos_y"] = 0
camera_properties["pos_z"] = 0
camera_properties["rot_x"] = 7.85
camera_properties["rot_y"] = 0
camera_properties["rot_z"] = 0
camera_properties["scale"] = 4.0#4.0

#root_directory = "/home/jonny/project/biofilm/results/"
#root_directory = "/home/b0343098/simbiotics/results/biofilm_thesis/1/"
#root_directory = "/home/b0343098/simbiotics/results/cm4/edge2/"
#root_directory = "/home/b0343098/simbiotics/results/form_alpha_t1/"
#root_directory = "/home/b0343098/simbiotics/results/gro/coop/alpha/"
root_directory = "/home/b0343098/simbiotics/results/gro/coop/againbro/"


machine = Machine()
#machine.addCriteria("prod1000000p0")
machine.addDataCriteria("geometry_image")
#machine.addParameter("deg", "deg")
#machine.addParameter("dif", "dif")
machine.setFormatter(FormatterRenderer())
		
#renderer.loadFiles(root_directory)
#renderer.printSortedResults()
#renderer.renderAllLastImages()
#renderer.renderAllVideos(1, 0)

renderer = Renderer(machine)
renderer.loadFilesFromSSH("hpc", root_directory)
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/form_alpha_t1/", camera_properties)
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/biofilm_thesis/1/", camera_properties)

#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/gro/coop/alpha/", camera_properties)
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/university/casestudies/gro/coop/", camera_properties)
renderer.renderIndexedImageFromSSH("hpc", "/home/jonny/university/casestudies/gro/coop/image_8/", 10, camera_properties)
#renderer.renderIndexedImageFromSSH("hpc", "/home/jonny/tools/testdata/gro/coop/againbro/prod1000000p0/", 13, camera_properties)

#renderer.renderLastCommonImageFromSSH("hpc", "/home/jonny/tools/testdata/gro/coop/alpha/", camera_properties)
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/pattern_final_1/", camera_properties)
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/cm4/edge2/", camera_properties)
