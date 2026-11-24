import math
import csv
import sys
from decimal import Decimal
from vector import Vector

class Processor(object):
	def setMachine(self, machine):
		self.machine = machine

class ProcessorVERDiffuse(Processor):
	def run(self, file, res) :
		
		# extract the time from the file name
		file_name_tokens = file.split("_")
		time = file_name_tokens[len(file_name_tokens)-1]
		time = time.split(".")[0] + "." + time.split(".")[1]
		
		threshold = 1
		
		# initialise output variables
		n = 0
		current = 0
		total_s1 = 0
		stable = True
		
		# open the .csv file
		with open(file, "rb") as csv_file: 
			for row in csv_file:
				tokens = str(row).split(",")
				
				n += 1
				if n == 1:
					continue
				if n == 2:
					total_s1 = tokens[2]
					previous_estimation = Decimal(total_s1)
					current_time = tokens[0]
					time_step = 0
					previous_time = 0.0
				else:
					current_time = tokens[0]
					time_step = Decimal(current_time) - Decimal(previous_time) - Decimal(deg_rate/1000)
				
				deg_rate = 0
				if "deg" in file:
					file_tokens = file.split("/")
					inner_tokens = file_tokens[7].split("_")
					deg_rate = inner_tokens[5]
					deg_rate = deg_rate.replace("p",".")
					deg_rate = deg_rate.replace("deg","")
					deg_rate = Decimal(deg_rate)
				
				decay = previous_estimation * time_step * deg_rate
				estimation = previous_estimation - decay

				current = tokens[2]

				#print "Deg rate = " + str(deg_rate)
				#print "Current time = " + str(current_time)
				#print "Previous time = " + str(previous_time)
				#print "Time step = " + str(time_step)
				#print "Current = " + str(current)
				#print "Estimation = " + str(estimation)
				#print "Difference = "+str(abs(float(estimation) - float(current)))

				if current == "NaN":
					stable = False
				elif math.isnan(float(current)):
					stable = False
				elif math.isnan(float(estimation)):
					stable = False
				elif abs(Decimal(estimation) - Decimal(current)) > threshold:
					stable = False
					#print "UNSTABLE"
					#print "------\n"
					break

				previous_estimation = estimation
				previous_time = current_time
				#print "\n"
				
		result = {}
		result["total_s1"] = float(total_s1)
		result["stable"] = stable
		return result
		
class ProcessorFORM(Processor):
	def run(self, file, res) :
		
		# extract the time from the file name
		file_name_tokens = file.split("_")
		time = file_name_tokens[len(file_name_tokens)-1]
		time = time.split(".")[0] + "." + time.split(".")[1]
		
		# initialise output variables
		max = 0
		position = 0
		pos = 0
		
		# open the .csv file
		with open(file, "rb") as csv_file:
			for row in csv_file:
				tokens = str(row).split(",")
				for token in tokens :
					# for each entry, strip it of unparsable characters
					token = token.replace("'","").replace("\n","")
					token = token.translate(None, '\'![]@#$\\n ')
					if not token :
						continue
					
					# if the current value is the highest seen, store it and the corresponding position
					value = float(token)
					if value > max :
						max = value
						position = pos
				pos = pos + 1
	 
		result = {}
		result["time"] = float(time)
		result["max"] = max
		result["position"] = (position * float(res))
		return result

class ProcessorFORMWindow(Processor):
	def cleantoken(self, token):
		#token = token.replace("'","").replace("\n","")
		#token = token.translate(None, '\'![]@#$\\n ')
		return token 
	
	def getTotalQuantityInWindow(self, index, window_width, results):
		total = 0
		count = 1
		for position, quantity in results.iteritems():
			if position.x >= index - window_width and position.x <= index + window_width:
				count += 1
				total += quantity
				
		return total / count
		
	def run(self, file, res) :
		
		# extract the time from the file name
		file_name_tokens = file.split("_")
		time = file_name_tokens[len(file_name_tokens)-1]
		time = time.split(".")[0] + "." + time.split(".")[1]
		
		# create a window
		window_width = 2
		
		# initialise output variables
		max = 0
		pos = 0
		
		results = {}
		
		# open the .csv file
		with open(file, "rb") as csv_file:
			n = 0
			for row in csv_file:
				if n == 0:
					n += 1
					continue
				tokens = str(row).split(",")
				x = float(self.cleantoken(tokens[0]))
				y = float(self.cleantoken(tokens[1]))
				z = float(self.cleantoken(tokens[2]))
				quantity = float(self.cleantoken(tokens[3]))
				
				result_position = Vector(x, y, z)
				results[result_position] = quantity
				
		world_size = self.machine.getWorldSize().x
		position = -world_size/2
		for i in range(-world_size/2, world_size/2):
			total_quantity_in_window = self.getTotalQuantityInWindow(i, window_width, results)
			if total_quantity_in_window >= max:
				if total_quantity_in_window == 0:
					continue
				if i < position:
					continue
				max = total_quantity_in_window
				position = i
				
		if ".csv" in time:
			return None
		result = {}
		result["time"] = float(time)
		result["value"] = max
		result["position"] = position + world_size/2
		return result
