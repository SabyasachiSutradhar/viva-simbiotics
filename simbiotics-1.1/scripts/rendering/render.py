import subprocess
import os
import errno   
import sys
import commands

sys.path.insert(0, 'scripts/analysis/')
from machine import * 
from file_grabber import * 
from formatter import *
		
class Renderer(object):
	path_to_simbiotics = ""
	results = []
	
	def __init__(self, machine):
		self.machine = machine
	
	

	def loadFiles(self, root_directory):
		self.machine.setRootDirectory(root_directory)
		self.machine.bufferDirectories()

		for directory in self.machine.results_directories:
			print "A results directory: " + directory

		self.tool = FileGrabber(self.machine)
		self.tool.load(directory, self.machine.res)
		self.stored = self.tool.files
		self.sortResults(self.stored)

		the_result = self.machine.getFormatter().format(directory, self.ordered)
		
		copied = deepcopy(the_result)
		self.results.append(copied)
		print str(copied) + "\n---"

	def sortResults(self, unsorted):
		self.ordered = self.sort(unsorted)

	def sort(self, unsorted):
		sorted = [None]*(len(unsorted)-2)
		for data in unsorted:
			tokens = data.split("_")
			if len(tokens) < 3:
				continue
			sorted[int(tokens[0])] = data
		return sorted
			
	def printSortedResults(self):
		for file in self.ordered:
			print "File: " + file
		
	def renderAllLastImages(self):
		for result in self.results:
			self.renderLastImage(result)
			
	def renderLastImage(self, result):
		directory = result.get("directory")
		max_index = result.get("max_index")
		min_index = result.get("min_index")
		
		last_image = result.get("stored")[max_index-1]
		self.renderTheImage(directory+last_image)
		
		
	def renderTheImage(self, image_file, camera_properties):
		pos_x = str(camera_properties.get("pos_x"))
		pos_y = str(camera_properties.get("pos_y"))
		pos_z = str(camera_properties.get("pos_z"))
		rot_x = str(camera_properties.get("rot_x"))
		rot_y = str(camera_properties.get("rot_y"))
		rot_z = str(camera_properties.get("rot_z"))
		scale = str(camera_properties.get("scale"))
		exec_line = "java -jar "+str(self.path_to_simbiotics)+"simbiotics.jar -config examples/configs/png.json -model "+image_file+" -pos_x "+pos_x+" -pos_y "+pos_y+" -pos_z "+pos_z+" -rot_x "+rot_x+" -rot_y "+rot_y+" -rot_z "+rot_z+" -scale "+scale
		self.child = subprocess.call([exec_line], shell=True, stdout=open('stdout.txt', 'wb'), stderr=open('stderr.txt', 'wb'))
			
	
	def renderAllVideos(self, interval, sleep_time):
		for result in self.results:
			self.renderVideo(result, interval, sleep_time)
					
	def renderVideo(self, result, interval, sleep_time):
		root = "geometry_image.csv"
		directory = result.get("directory")
		start = int(result.get("min_index"))
		end = int(result.get("max_index"))-1
		interval = interval
		sleep_time = sleep_time
			
		exec_line = "java -jar "+str(self.path_to_simbiotics)+"simbiotics.jar -config examples/configs/animation.json -launch_mode animation -renderer_start "+str(start)+" -renderer_end "+str(end)+" -renderer_interval "+str(interval)+" -renderer_sleep_time "+str(sleep_time)+" -renderer_root "+root+" -renderer_directory "+directory+" -results "+directory
		self.child = subprocess.Popen([exec_line], shell=True, stdout=open('stdout.txt', 'wb'), stderr=open('stderr.txt', 'wb'))
	
	def loadFilesFromSSH(self, target, root_directory):
		self.machine.setRootDirectory(root_directory)
		exec_line = "ssh "+target+" ls "+self.machine.root_directory
		exit_flag, output = commands.getstatusoutput(exec_line)
		
		folders = output.split("\n")
		

		for folder in folders:
			if not self.machine.isATarget(folder):
				print "Skipping folder ["+folder+"]"
				continue
			print "Loading folder ["+folder+"]"
			exec_line = "ssh "+target+" ls "+self.machine.root_directory+folder+"/"
			exit_flag, output = commands.getstatusoutput(exec_line)
			files = output.split("\n")
			
			image_files = []
			for file in files:
				for criteria in self.machine.data_file_criteria :
					if criteria in file :
						if len(file.split("_")) < 3:
							continue
						image_files.append(file)
			
			if len(image_files) == 0:
				continue
				
			sorted = [None]*len(image_files)
			for data in image_files:
				tokens = data.split("_")
				if len(tokens) < 3:
					continue
				sorted[int(tokens[0])] = data
			
			min = 9999999
			max = 0
			for image in sorted:
				index = int(image.split("_")[0])
				if index < min:
					min = index
				if index > max:
					max = index
					
			result = {}
			result["min_index"] = min
			result["max_index"] = max
			result["directory"] = self.machine.root_directory+folder
			result["folder"] = folder
			result["stored"] = sorted
			print "Loaded: ["+result.get("directory")+"] min: "+str(min)+" max: "+str(max)
			self.results.append(result)
	
	def renderAllImagesSSH(self, target, target_folder, destination, camera_properties):
		for result in self.results:
			print result
			min = result.get("min_index")
			max = result.get("max_index")-1
			stored = result.get("stored")
			folder = result.get("folder")
			if not folder == target_folder:
				continue
				
			
			exec_line = "mkdir -p "+destination
			exit_flag, output = commands.getstatusoutput(exec_line)
			
		
			for i in range(min,max):
				
				image_file = str(i)+"_geometry_image.csv"
				full_path = target+":"+result.get("directory")+"/"+image_file
			
				exec_line = "scp "+full_path+" "+destination
				exit_flag, output = commands.getstatusoutput(exec_line)
				
				self.renderTheImage(destination+image_file, camera_properties)
				png_file = destination+image_file.replace(".csv",".png")
			
				exec_line = "mv "+png_file+" "+destination+folder+"_"+image_file.replace(".csv",".png")
				exit_flag, output = commands.getstatusoutput(exec_line)
				exit_flag, output = commands.getstatusoutput("rm "+destination+"*csv")
		
	def renderIndexedImageFromSSH(self, target, destination, index, camera_properties):
		for result in self.results:
			print result
			folder = result.get("folder")
			image_file = str(index)+"_geometry_image.csv"
			full_path = target+":"+result.get("directory")+"/"+image_file
			
			exec_line = "mkdir -p "+destination
			exit_flag, output = commands.getstatusoutput(exec_line)
			
			exec_line = "scp "+full_path+" "+destination
			exit_flag, output = commands.getstatusoutput(exec_line)
		
			
			self.renderTheImage(destination+image_file, camera_properties)
			png_file = destination+image_file.replace(".csv",".png")
		
			exec_line = "mv "+png_file+" "+destination+folder+"_"+image_file.replace(".csv",".png")
			exit_flag, output = commands.getstatusoutput(exec_line)
			exit_flag, output = commands.getstatusoutput("rm "+destination+"*csv")
			
	def renderLastCommonImageFromSSH(self, target, destination, camera_properties):
		current_max = 9999999
		for result in self.results:
			max = result.get("max_index")-1
			
			if max < current_max:
				current_max = max
			
		for result in self.results:
			print result
			folder = result.get("folder")
			image_file = str(current_max)+"_geometry_image.csv"
			full_path = target+":"+result.get("directory")+"/"+image_file
			
			exec_line = "mkdir -p "+destination
			exit_flag, output = commands.getstatusoutput(exec_line)
			
			exec_line = "scp "+full_path+" "+destination
			exit_flag, output = commands.getstatusoutput(exec_line)
		
			
			self.renderTheImage(destination+image_file, camera_properties)
			png_file = destination+image_file.replace(".csv",".png")
		
			exec_line = "mv "+png_file+" "+destination+folder+"_"+image_file.replace(".csv",".png")
			exit_flag, output = commands.getstatusoutput(exec_line)
			exit_flag, output = commands.getstatusoutput("rm "+destination+"*csv")
						
	def renderLastImageFromSSH(self, target, destination, camera_properties):
		for result in self.results:
			print result
			max = result.get("max_index")-1
			folder = result.get("folder")
			image_file = str(max)+"_geometry_image.csv"
			full_path = target+":"+result.get("directory")+"/"+image_file
			
			exec_line = "mkdir -p "+destination
			exit_flag, output = commands.getstatusoutput(exec_line)
			
			exec_line = "scp "+full_path+" "+destination
			exit_flag, output = commands.getstatusoutput(exec_line)
		
			
			self.renderTheImage(destination+image_file, camera_properties)
			png_file = destination+image_file.replace(".csv",".png")
		
			exec_line = "mv "+png_file+" "+destination+folder+"_"+image_file.replace(".csv",".png")
			exit_flag, output = commands.getstatusoutput(exec_line)
			exit_flag, output = commands.getstatusoutput("rm "+destination+"*csv")
			
