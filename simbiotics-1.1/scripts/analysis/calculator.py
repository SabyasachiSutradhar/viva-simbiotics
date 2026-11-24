import os
import sys
import processor
from result import Result

class Calculator(object) :
	def __init__(self, machine) :
		self.results = []
		self.machine = machine

	def isATarget(self, filename) :
		for criteria in self.machine.data_file_criteria :
			if criteria in filename :			
				return True
			else :
				continue
		return False

	def clear(self) :
		self.results = []

	def process(self, directory, filename, res) :
		result = self.machine.getProcessor().run(directory+filename, res)
		if not result:
			return
		self.results.append(result)
	
	def load(self, directory, res) :
		n = 0
		for filename in os.listdir(directory) :
			if self.isATarget(filename) :				
				if n == 0 :
					print "...first file is ["+filename+"]"
				n = n + 1
				self.process(directory, filename, res)
				continue
			else:
				continue
