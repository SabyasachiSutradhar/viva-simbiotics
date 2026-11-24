import sys
import os
from vector import Vector
from glob import glob
from calculator import Calculator
from copy import deepcopy
import csv

## MACHINE
class Machine(object) :
	def __init__(self) :
		self.results = []
		self.results_directories = []
		self.file_exceptions = []
		self.file_criteria = []
		self.data_file_exceptions = []
		self.data_file_criteria = []
		self.parameters = {}
		self.parameter_order = []
		self.root_directory = ""
		self.res = 0.375
	
	def setRes(self, res) :
		self.res = res

	def addException(self, exception) :
		self.file_exceptions.append(exception)

	def addCriteria(self, criteria) :
		self.file_criteria.append(criteria)

	def addDataException(self, data_exception) :
		self.data_file_exceptions.append(data_exception)

	def addDataCriteria(self, data_criteria) :
		self.data_file_criteria.append(data_criteria)

	def isAnException(self, directory) :
		if len(self.file_exceptions) == 0 :
			return False

		for exception in self.file_exceptions :
			if exception in directory :
				return True
		return False
	
	def hasCriteria(self, directory) :
		if len(self.file_criteria) == 0 :
			return True

		for criteria in self.file_criteria :
			if criteria in directory :
				return True
		return False

	def isATarget(self, directory) :
		return (not self.isAnException(directory)) and self.hasCriteria(directory)
	 
	def getAllDirectoriesIn(self, root_directory) :
		return glob(root_directory+"*/")

	def addResultsDirectory(self, results_directory) :
		print "Added results directory: " + results_directory
		self.results_directories.append(results_directory)

	def walk_through_files(path, file_extension='.html'):
		for (dirpath, dirnames, filenames) in os.walk(path):
			for filename in filenames:
				if filename.endswith(file_extension): 
					yield os.path.join(dirpath, filename)
	
	def loadAllFrom(self, root_directory) :
		for fname in self.walk_through_files(root_directory):
    			print(fname)

	def loadAllResults(self) :
		for results_directory in self.results_directories :
			self.loadResults(results_directory)

	def setRootDirectory(self, root_directory):
		self.root_directory = root_directory
		
	def bufferDirectories(self) :
		for directory in self.getAllDirectoriesIn(self.root_directory) :
			if self.isATarget(directory) :
				self.addResultsDirectory(directory)

	def loadResults(self, directory) :
		tool = Calculator(self)
		tool.load(directory, self.res)
		stored = tool.results

		the_result = self.getFormatter().format(directory, stored)
		
		copied = deepcopy(the_result)
		self.results.append(copied)
		print str(copied) + "\n---"

		
	def printAllResults(self) :
		for result in self.results :
			print result

	def save(self, file) :
		self.writer.save(file)
	
	def runAll(self, root_directory, output_file) :	
		self.bufferDirectories(root_directory)
		self.loadAllResults()
		self.saveWithVelocity(output_file)

	def addParameter(self, parameter_name, parameter_id):
		self.parameters[parameter_id] = parameter_name
		self.parameter_order.append(parameter_id)
		
	def getParametersInOrder(self):
		return self.parameter_order
		
	def setProcessor(self, processor):
		self.processor = processor
		self.processor.setMachine(self)
		
	def getProcessor(self):
		return self.processor
		
	def setFormatter(self, formatter):
		self.formatter = formatter
		self.formatter.setMachine(self)
		
	def getFormatter(self):
		return self.formatter
		
	def setWriter(self, writer):
		self.writer = writer
		self.writer.setMachine(self)
		
	def getWriter(self):
		return self.writer

	def setSortingParameter(self, parameter):
		self.sorting_parameter = parameter

	def getSortingParameter(self):
		return self.sorting_parameter

	def setWorldSize(self, x, y, z):
		self.world_size = Vector(x, y, z)

	def getWorldSize(self):
		return self.world_size
