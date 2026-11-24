
class Formatter(object):
	def setMachine(self, machine):
		self.machine = machine
		
class FormatterVERDiffuse(Formatter):
	def format(self, directory, stored):
		print directory
		parameters = directory.split("/")[7]
		
		grid_depth = parameters.split("_")[4]
		grid_depth = grid_depth.strip("grid")
		diffusion_rate = parameters.split("_")[3]
		diffusion_rate = diffusion_rate.strip("dif")
		time_step = parameters.split("_")[2]
		time_step = time_step.strip("t")

		stable = True
		total_s1 = 0

		for result in stored :
			total_s1 = result["total_s1"]
			stable = result["stable"]
		
		print "...processing ["+directory+"]"

		dif_rate = float(diffusion_rate.replace("p", "."))
		time_step = float(time_step.replace("p", "."))
		
		result = {}
		result["dif_rate"] = dif_rate
		result["time_step"] = time_step
		result["grid_depth"] = grid_depth
		result["total_s1"] = total_s1
		result["stable"] = stable
		result["directory"] = directory
		return result
	

class FormatterFORM(object):
	def format(self, directory, stored):
		parameters = directory.split("/")[7]
		diffusion_rate = parameters.split("_")[1]
		diffusion_rate = diffusion_rate.strip("dif")
		degradation_rate = parameters.split("_")[2]
		degradation_rate = degradation_rate.strip("deg")

		max_position = -self.machine.getWorldSize().x/2
		corresponding_value = 0
		corresponding_time = 0

		for result in stored :
			if(result["position"] > max_position) :
				max_position = result["position"]
				corresponding_value = result["value"]
				corresponding_time = result["time"]
		
		print "...processing ["+directory+"]"

		dif_rate = float(diffusion_rate.replace("p", "."))
		deg_rate = float(degradation_rate.replace("p", "."))
		
		result = {}
		result["dif_rate"] = dif_rate
		result["deg_rate"] = deg_rate
		result["max_position"] = max_position
		result["corresponding_value"] = corresponding_value
		result["corresponding_time"] = corresponding_time
		result["directory"] = directory
		return result 

class FormatterFORMWindow(Formatter):
	def format(self, directory, stored):
		parameters_index = len(directory.split("/"))-2
		parameters = directory.split("/")[parameters_index]
		
		print directory
		print "PARAMETERS: " + str(parameters)
		all_parameters = {}
		n = 2
		for a_parameter in self.machine.getParametersInOrder():
			tokens = parameters.split("_")
			if n >= len(tokens):
				break
				
			tmp = tokens[n]
			tmp = tmp.replace("p",".")
			tmp = tmp.replace(a_parameter,"")
			all_parameters[a_parameter] = tmp
			n += 1	

		max_position = -self.machine.getWorldSize().x/2
		corresponding_value = 0
		corresponding_time = 0

		for result in stored :
			if(result["position"] > max_position) :
				max_position = result["position"]
				corresponding_value = result["value"]
				corresponding_time = result["time"]
		
		print "...processing ["+directory+"]"
		
		result = {}
		
		for a_parameter in self.machine.getParametersInOrder():
			result[self.machine.parameters.get(a_parameter)] = all_parameters.get(a_parameter)

		result["position"] = max_position
		result["value"] = corresponding_value
		result["time"] = corresponding_time
		result["directory"] = directory
		return result 

class FormatterRenderer(Formatter):
	def format(self, directory, stored):
		min_index = 999999
		max_index = 0
		
		for file in stored:
			tokens = file.split("_")
			if len(tokens) < 3:
				continue
			value = int(tokens[0])
			if value < min_index:
				min_index = value
			if value > max_index:
				max_index = value
						
		result = {}
		result["directory"] = directory
		result["stored"] = stored
		result["min_index"] = min_index
		result["max_index"] = max_index
		return result 
