import sys
import csv

class Sorter(object):
	def load(self, file) :
		
		row_counter = 0
		
		self.headers = []
		self.data = []
		
		# open the .csv file
		with open(file, "rb") as csv_file:
			for row in csv_file:

				obj = {}
				
				tokens = str(row).split(",")
				
				row_counter += 1
				if row_counter == 1:
					for i in range(len(tokens)):
						self.headers.append(tokens[i].replace("'","").replace("\n","").replace('"','').replace('\n',''))
					continue
					
				for i in range(len(tokens)):
					token = tokens[i]
					
					# for each entry, strip it of unparsable characters
					token = token.replace("'","").replace("\n","").replace("\n","").replace('"', '').replace('\n','')
					token = token.translate(None, '\'![]@#$\\n ')
					if not token :
						continue
					
					print self.headers[i] + " = " + token
					obj[self.headers[i]] = token
				
				self.data.append(obj)
				
	def sort(self, criteria):
		self.data = sorted(self.data, key=lambda obj: obj[criteria])
	 
	def save(self, file) :
		with open(file, "wb") as csv_file: 
			csv_writer = csv.writer(csv_file, quotechar='"', quoting=csv.QUOTE_MINIMAL, lineterminator="\n")
			csv_writer.writerow(self.headers)
			for obj in self.data :
				obj_data = []
				for i in range(len(self.headers)):
					obj_data.append(obj[self.headers[i]].replace("\n",""))
				csv_writer.writerow(obj_data)
		print "Saved to file ["+file+"]"
		
		
file = sys.argv[1]
new_file = sys.argv[2]
criteria = sys.argv[3]

sorter = Sorter()
sorter.load(file)
sorter.sort(criteria)
sorter.save(new_file)
