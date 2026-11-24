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
camera_properties["scale"] = 5.0#4.0

#root_directory = "/home/jonny/project/biofilm/results/"
root_directory = "/home/b0343098/simbiotics/results/biofilm_thesis/large/"
#root_directory = "/home/b0343098/simbiotics/results/cm4/edge2/"
#root_directory = "/home/b0343098/simbiotics/results/form_alpha_t1/"


machine = Machine()
#machine.addCriteria("fr1p0")
#machine.addCriteria("len1p0")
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
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/biofilm_thesis/large/", camera_properties)
#renderer.renderLastCommonImageFromSSH("hpc", "/home/jonny/tools/testdata/biofilm_thesis/large/", camera_properties)
renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/biofilm_thesis/large/all/", camera_properties)
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/gro/comp/again/", camera_properties)
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/pattern_final_1/", camera_properties)
#renderer.renderLastImageFromSSH("hpc", "/home/jonny/tools/testdata/cm4/edge2/", camera_properties)
