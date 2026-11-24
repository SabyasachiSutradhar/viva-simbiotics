import subprocess
import os
import errno
import time
import signal
import qUtility
from threading import Thread
from time import sleep
from kivy.clock import Clock, mainthread
from kivy.app import App


class Simbiotics():
	path_to_simbiotics = ""
	queue = []
	children = []
	return_codes = []
	child = None
	running = False
	halt = True
	currently_running_counter = 0
	
	max_logfile_size = 50 * 1024
	
	def __init__(self):
		self.children = []
         
		   
	def runSimbiotics(self, data, parallel=False, store_files=True):
		
		#if store_files:
		#	qUtility.getModelEditorScreen().stored_model_dir = qUtility.getModelEditorScreen().model_dir
		#	qUtility.getModelEditorScreen().stored_model_file = qUtility.getModelEditorScreen().model_file

		self.running = True
		self.halt = False
		model = data[0]
		config = data[1]
		parameters = data[2]
		results = data[3]
		xms = data[4]
		xmx = data[5]
		exec_line = "java -jar -Xms"+str(xms)+"m -Xmx"+str(xmx)+"m "+str(self.path_to_simbiotics)+"simbiotics.jar -config "+str(config)+" -model "+str(model)

		stdout = 'stdout.txt'
		stderr = 'stderr.txt'
		
		## If there is a parameter file/results specified them update the execution line/stdout/err paths accordingly
		if parameters:
			if not parameters.isspace():
				exec_line += " -parameters " + str(parameters)
		if results:
			if not results.isspace():
				exec_line += " -results " + str(results)
				stdout = str(results) + stdout
				stderr = str(results) + stderr
			if not results == "" and not results == '':
				qUtility.mkdir_p("/".join(results.split("/")[:-1]))		
		else:
			stdout = "logs/"+stdout	
			stderr = "logs/"+stderr	
		
		app = App.get_running_app()
		screen = app.root.get_screen("model_edit")
		screen.last_action = "Run"
		screen.displayInfo()
		
		print "=== Easybiotics loading simbiotics ===\n...exec_line: " + exec_line + "\n\n...see ["+stdout+"] and ["+stderr+"] for Simbiotics logging"
		
		self.logRun(exec_line, data, parallel)
		
		self.launch(parallel, exec_line, stdout, stderr)
	
	def isRunning(self):
		return self.running
		
	def getQueue(self):
		return self.queue
		
	@mainthread
	def launch(self, parallel, exec_line, stdout, stderr):
		print "Currently running: " + str(self.currently_running_counter)
		print "len(children): " + str(len(self.children))
		if not parallel:
			if self.currently_running_counter > 0:
				self.queue.append((parallel, exec_line, stdout, stderr))
				return
		self.execute(parallel, exec_line, stdout, stderr)
		
	
	def execute(self, parallel, exec_line, stdout, stderr):			
		self.addChildProcess(subprocess.Popen([exec_line], shell=True, stdout=open(stdout, 'wb'), stderr=open(stderr, 'wb'), preexec_fn=os.setsid))
		self.currently_running_counter = self.currently_running_counter + 1
		
	@mainthread
	def addChildProcess(self, process):
		self.children.append(process)
		thread = Thread(target=self.checkReturnCodes, args = (process, ))
		thread.start()
		
	def checkReturnCodes(self, process):
		print "Checking simulation return code for process ["+str(process)+"]"
		
		returncode = process.communicate()
		
		print "Return code: " + str(returncode)
		
		self.return_codes.append(returncode)
		self.currently_running_counter = self.currently_running_counter - 1
		if process in self.children:
			self.children.remove(process)
		
		if len(self.children) == 0:
			self.running = False
		
		if len(self.queue) > 0:
			details = self.queue.pop(0)
			self.execute(details[0], details[1], details[2], details[3])	
		
				
	def stopSimulations(self, stop_all):
		self.running = False
		self.halt = stop_all
		num_of_sims = len(self.children)
		self.stopSimulation()
		app = App.get_running_app()
		screen = app.root.get_screen("model_edit")
		##if screen.stored_model_file is not "":
			##screen.model_file = screen.stored_model_file
			##screen.stored_model_file = ""
		##if screen.stored_model_dir is not "":
			##screen.model_dir = screen.stored_model_dir
			##screen.stored_model_dir = ""
		self.queue = []
		self.return_codes = []
		self.children = []
		self.child = None
		if num_of_sims > 0:
			screen.last_action = "Stopped all simulations"
		else:
			screen.last_action = "No simulations to stop"
			
		 
	def stopSimulation(self):
		try:
			for child in self.children:
				if isinstance(child, int):
					pid = child
				else:
					pid = child.pid
				os.killpg(os.getpgid(pid), signal.SIGTERM)
		except Exception, e:
			print "Simulator.stopSimulation() - Issue terminating simulations by process ID, maybe the process had already finished.\nError shown below:\n\n"
			print e
					
	def logRun(self, exec_line, data, parallel):
		app = App.get_running_app()
		screen = app.root.get_screen("model_edit")
		logfile = screen.simulation_log_file
		
		model = data[0]
		config = data[1]
		parameters = data[2]
		results = data[3]
		xms = data[4]
		xmx = data[5]
		
		if not results:
			results = os.getcwd() + "/results/"
		else:
			if not results[0] == "/":
				results = os.getcwd() + "/" + results
				
		ts = time.gmtime()
		line = time.strftime("%Y-%m-%d %H:%M:%S", ts)
		line += "\t"+str(exec_line)
		line += "\nModel: "+str(model)
		line += "\nConfig: "+str(config)
		line += "\nResults: "+str(results)
		line += "\nParallelised: "+str(parallel)
		line += "\n\n"
		  
		with open(logfile, 'a') as the_file:
			the_file.write(line)
		
		data = None
		if os.path.getsize(logfile) > self.max_logfile_size: 
			with open(logfile, 'r') as the_file:
				data = the_file.read().splitlines(True)
				
		if data:
			with open(logfile, 'w') as fout:
				fout.writelines(data[1:])		
