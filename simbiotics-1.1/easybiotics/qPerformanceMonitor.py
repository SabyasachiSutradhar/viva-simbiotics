from __future__ import print_function
import os
import psutil

class qPerformanceMonitor(object):
	
	def __init__(self, model_editor):
		self.model_editor = model_editor
		self.pid = os.getpid()
		self.py = psutil.Process(self.pid)

	def getScriptMemoryUsage(self):
		return str(self.py.memory_info()[0]/2.**30)
	
	def getCpuUsage(self):
		return str(psutil.cpu_percent())
		
	def getMemoryUsage(self):
		return str(self.py.get_memory_info()[0] / float(2 ** 20))
