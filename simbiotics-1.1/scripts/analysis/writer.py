import csv

class Writer(object):
	def setMachine(self, machine):
		self.machine = machine

class WriterVERDiffuse(Writer):
	def save(self, file) :
		with open(file, "w") as csv_file: 
			csv_writer = csv.writer(csv_file, quotechar='|', quoting=csv.QUOTE_MINIMAL)
			csv_writer.writerow(["dif", "time_step", "grid_depth", "total_s1", "stable", "id"])
			sorted_results = self.sortResults()
			for result in sorted_results :
				csv_writer.writerow([result["dif_rate"], result["time_step"], result["grid_depth"], result["total_s1"], result["stable"], result["directory"]])
		print "Saved to file ["+file+"]"
	
	def sortResults(self) :
		return sorted(self.machine.results, key=lambda result: result[self.machine.getSortingParameter()])
		
class WriterFORM(Writer):
	def save(self, file) :
		with open(file, "w") as csv_file: 
			csv_writer = csv.writer(csv_file, quotechar='|', quoting=csv.QUOTE_MINIMAL)
			csv_writer.writerow(["dif", "deg", "position", "value", "time", "velocity", "id"])
			sorted_results = self.sortResults()
			for result in sorted_results :
				velocity = result.position / result.time
				csv_writer.writerow([result["dif_rate"], result["deg_rate"], result["position"], result["value"], result["time"], velocity, result["directory"]])
		print "Saved to file ["+file+"]"

	def sortResults(self) :
		return sorted(self.machine.results, key=lambda result: result["dif_rate"])
		
class WriterFORMWindow(Writer):
	def save(self, file) :
		with open(file, "w") as csv_file: 
			csv_writer = csv.writer(csv_file, quotechar='|', quoting=csv.QUOTE_MINIMAL)
			all_parameters = []
			for parameter in self.machine.getParametersInOrder():
				parameter_id = self.machine.parameters.get(parameter)
				all_parameters.append(parameter_id)
			all_parameters.append("position")
			all_parameters.append("value")
			all_parameters.append("time")
			all_parameters.append("velocity")
			all_parameters.append("id")
			row = all_parameters
			#row = ["dif", "position", "value", "time", "velocity", "id"]
			csv_writer.writerow(row)
			sorted_results = self.sortResults()
			for result in sorted_results :
				velocity = 1
				time = result["time"]
				if not float(time) == 0.0:
					velocity = result["position"] / time
				#result_row = [result["dif"], result["position"], result["value"], result["time"], velocity, result["directory"]]
				result_row = []
				for parameter in self.machine.getParametersInOrder():
					result_row.append(result.get(parameter))
				result_row.append(result["position"])
				result_row.append(result["value"])
				result_row.append(result["time"])
				result_row.append(velocity)
				result_row.append(result["directory"])
				csv_writer.writerow(result_row)
		print "Saved to file ["+file+"]"

	def sortResults(self) :
		return sorted(self.machine.results, key=lambda result: result["dif"])
