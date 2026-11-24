import subprocess
import os
import errno    

class LaunchHPC(object):
	def __init__(self):
		pass

	def mkdir_p(self, path):
		try:
			os.makedirs(path)
		except OSError as exc: 
			if exc.errno == errno.EEXIST and os.path.isdir(path):
				pass
			else:
				raise
		
	def launch(self, model, config, parameter_file, results_target):
		print "Launching model ["+parameter_file+"] to results ["+results_target+"]"
		
		exec_line = "./boot_simbiotics "+config+" "+model+" "+parameter_file+" "+results_target+" "+str(2)
		print "config: " + config
		print "model: " + model
		print "params: " + parameter_file
		print "results: " + results_target
		print "exec_line: " + exec_line + "\n\n"
		self.mkdir_p(results_target)
		subprocess.call([exec_line], shell=True, stdout=open(results_target+'stdout.txt', 'wb'), stderr=open(results_target+'stderr.txt', 'wb'))
	
class LaunchPC(object):
	def __init__(self):
		pass
		
	def launch(self, model, config, parameter_file, results_target):
		print "Launching model ["+parameter_file+"] to results ["+results_target+"]"
		
		exec_line = "java -jar simbiotics.jar -config "+config+" -model "+model+" -parameters "+parameter_file+" -results "+results_target
		print "  -> config: " + config
		print "  -> model: " + model
		print "  -> params: " + parameter_file
		print "  -> results: " + results_target + "\n"
		print "  -> exec_line: " + exec_line + "\n"
		print "  -> cwd: " + os.getcwd() + "\n"
		subprocess.call([exec_line], shell=True, stdout=open(results_target+'stdout.txt', 'wb'), stderr=open(results_target+'stderr.txt', 'wb'))

class ParameterStorage(object):
	target = ""
	sweeper = ""
	
	def __init__(self, target, sweeper):
		self.target = target
		self.sweeper = sweeper
					
class ParameterSweeper(object):
	def __init__(self, target, name, value_range, interval, parent=None, child=None):
		self.target = target
		self.name = name
		self.value_range = value_range
		self.interval = interval
		self.parent = parent
		self.child = child
		self.parameter_values = self.interpretRange(value_range, interval)
		self.current_value = self.parameter_values[0]
		
	def setPath(self, path):
		self.path = path
		
	def setGenerator(self, generator):
		self.generator = generator
		
	def addChild(self, child):
		self.child = child
		child.parent = self
		child.generator = self.generator
	
	def saveFile(self, parameter_dictionary):
		if self.parent:
			parameter_dictionary[self.path+"_"+self.target] = ParameterStorage(self.target, self)
			self.parent.saveFile(parameter_dictionary)
		else:
			parameter_dictionary[self.path+"_"+self.target] = ParameterStorage(self.target, self)
			self.generator.saveModelFile(parameter_dictionary)
	
	def execute(self):
		for value in self.parameter_values:
			self.current_value = value
			if self.child:
				self.child.execute()
			else:
				self.saveFile({})
				
	def frange(self, start, stop, step, equal_to=False):
		i = start
		if equal_to:
			while i <= stop:
				yield i
				i += step
		else:
			while i < stop:
				yield i
				i += step
				
	def interpretRange(self, the_range, the_interval):
		try:
			tokens = the_range.split(",")
			values = []
			if len(tokens) > 1:
				for a_value in tokens:
					values.append(a_value.replace("[", "").replace("]", ""))
			else:
				tokens = the_range.split("-")
				lower_bounds = float(tokens[0].replace("[","").replace("]",""))
				upper_bounds = float(tokens[1].replace("[","").replace("]",""))
				the_interval = float(the_interval)
				
				for i in self.frange(lower_bounds, upper_bounds, the_interval, True):
					values.append(i)
					
			return values	
		except:
			print "Error! Could not interpret range"
			return []	
		
class ParameterGenerator(object):	
	
	java_model=True
	model_editor=None
	json_path=""
	
	def __init__(self):
		self.model_files = {}
	
	def setJavaModel(self, java_model):
		self.java_model = java_model
		
	def setModelEditor(self, model_editor):
		self.model_editor = model_editor
		
	def setJSONPath(self, json_path):
		self.json_path = json_path
		
	def resolveFile(self):
		self.file = str(self.file_path)+str(self.model_name)+"_params.txt"
		
	def loadFile(self, file) :
		text_file = open(file, "r")
		lines = text_file.readlines()
		text_file.close()
		return lines
		
	def setModelName(self, model_name):
		self.model_name = model_name
	
	def setModelPath(self, model_path):
		self.model_path = model_path
		
	def setConfig(self, config):
		self.config = config
			
	def setFilePath(self, file_path):
		self.file_path = file_path
	
	def setResults(self, results_dir):
		self.results_dir = results_dir
		
	def setRootParameter(self, root):
		self.root = root
		self.root.setGenerator(self)
			
	def createParameterFiles(self):
		if not self.root:
			print "There are no parameter sweep objects defined - cancelling simulation run"
			return
		self.root.execute()
			
	def saveModelFile(self, parameter_dictionary):
		if not self.java_model:
			self.saveJSONModelFile(parameter_dictionary)
			return
		descriptor = self.generateDescriptor(parameter_dictionary)
		descriptor = descriptor.replace(" ", "")
		descriptor = descriptor.replace(".", "p")
		new_file = self.model_name + descriptor + ".txt"
		print "generating parameter file for: " + new_file
		new_file_object = open(new_file, "w")
		lines = self.loadFile(self.file)
		for line in lines :
			new_file_object.write(str(self.processLine(line, parameter_dictionary)))
		new_file_object.close()
		print "\n"
		self.model_files[new_file] = descriptor
		
	def saveJSONModelFile(self, parameter_dictionary):
		descriptor = self.generateDescriptor(parameter_dictionary)
		descriptor = descriptor.replace(" ", "")
		descriptor = descriptor.replace(".", "p")
		new_file = self.model_name + descriptor + ".json"
		
		directory = self.json_path+self.model_name.replace(".json", "")
		directory = directory +"_sweep"
		
		#print "generating model file: " + directory+"/"+new_file

		if not os.path.exists(directory):
			os.makedirs(directory)
		
		original_values = {}
		for id, obj in parameter_dictionary.iteritems():
			target = obj.target
			sweeper = obj.sweeper
			full_path = sweeper.path + target
			original_values[target] = self.model_editor.tree_manager.getEntryData(full_path)
			self.model_editor.tree_manager.updateEntryIn(full_path, sweeper.current_value, self.model_editor.master_tree['data'])
		
		#print "new_file: " + new_file
		#print "dir: " + directory+"/"
		self.model_editor.model_manager.saveModelFileAs(new_file, directory+"/", False)	
		
		## after generating all the modified files for the parameter sweep,
		## reset the value to the original
		for id, obj in parameter_dictionary.iteritems():
			target = obj.target
			sweeper = obj.sweeper
			full_path = sweeper.path + target
			self.model_editor.tree_manager.updateEntryIn(full_path, original_values.get(target), self.model_editor.model_tree['data'])
		
		## store it (parameter sweeper will the run all the json models)
		#print "key: " + directory+"/"+new_file
		#print "value: " + self.model_editor.parameter_sweep_results_dir+self.model_name+descriptor+"/"
		self.model_editor.parameter_sweeper.json_models[directory+"/"+new_file] = self.model_editor.parameter_sweep_results_dir+self.model_name+descriptor+"/"
			
	def processLine(self, line, parameter_dictionary) :
		make_new_line = False
		tokens = line.split(" ")
		
		## if it's a comment return the comment
		if tokens[0][0] == "[" :
			return line
			
		for id, obj in parameter_dictionary.iteritems():
			target = obj.target
			sweeper = obj.sweeper
			if tokens[0] == target :
				print "  ->Setting "+target+" from ["+tokens[3].replace("\n", "")+"] to ["+str(sweeper.current_value).replace(" ", "")+"]"
				tokens[3] = sweeper.current_value
				make_new_line = True	
		new_line = ""
		
		for i in range(len(tokens)) :
			new_line += str(tokens[i])
			if i != len(tokens)-1 :
				new_line += " "
				
		if make_new_line :
			new_line += "\n"
			
		return new_line

	def runAllSimulations(self, launcher):
		for parameter_file, descriptor in self.model_files.iteritems():
			model = self.model_path+"."+self.model_name
			results_target = self.results_dir+self.model_name+descriptor+"/"
			launcher.launch(model, self.config, parameter_file, results_target)
				
	def generateDescriptor(self, parameter_dictionary):
		descriptor_string = "_"
		for id, obj in parameter_dictionary.iteritems():
			target = obj.target
			sweeper = obj.sweeper
			value_text = sweeper.current_value
			parent = sweeper.path.split("/")[len(sweeper.path.split("/"))-2]
			descriptor_string += str(parent)+"_"+str(sweeper.name)+str(value_text)+"_"
		descriptor_string = descriptor_string[:-1]
		return descriptor_string
					

