import subprocess
import os
import errno   
import sys
import commands
import json
import ast
from jsonschema import validate

sys.path.insert(0, 'scripts/analysis/')
sys.path.insert(0, 'scripts/rendering/')
from machine import * 
from file_grabber import * 
from formatter import *

class JSONValidator(object):
	def __init__(self):
		pass
		
	def validateModel(self, model, json_schema):
		validate(model, json_schema)
		
	def validateLibrary(self, library, json_schema):
		validate(library, json_schema)		
		
	def validateModelBindings(self, model):
		pass
			
	def validateModelAgainstLibraryOld(self, model, library):
		print "Model: " + str(model.get("id"))
		print "Library: " + str(library.get("id"))
		print "\n\n"
		
		## first check that all root modules in the model are present in the library
		for model_item in model.get("data"):
			found = False
			for library_item in library.get("data"):
				if model_item.get("id") == library_item.get("id"):
					found = True
					print "Found: " + str(model_item.get("id"))
					break
			if not found:
				print "Not found: " + str(model_item.get("id"))
				
		print "\n---\n"
			
		## then check that all modules in the model are present in the corresponding library modules 
		for model_item in model.get("data"):
			item = None
			
			# get the corresponding library item
			for library_item in library.get("data"):
				if model_item.get("id") == library_item.get("id"):
					item = library_item
					break
				
				
			# loop through all children in module item
			for model_child in model_item.get("data"):
				#print str(model_child.get("id")) + "\t --> \t" + str(model_child.get("data"))
				check_type = True
				found = False
				
				if not isinstance(model_child.get("data"), list):
					check_type = False
					
					
				if check_type: 
					for model_grandchild in model_child.get("data"):
						if "_type" not in model_grandchild.get("id"):
							continue
						for library_child in item.get("data"):
							if library_child.get("id") == model_grandchild.get("data"):
								found = True
								print "Found: " + str(model_grandchild.get("data"))
								break
								
					if not found:
						for library_child in item.get("data"):
							if library_child.get("id") == model_child.get("id"):
								found = True
								print "Found: " + str(model_child.get("id"))
					if not found:
						print "Not found: " + str(model_child.get("id"))
		
		

with open("system/model_schema.json") as data_file:
	text = data_file.read()
	text = text.replace("'", '"')
with open("system/model_schema.json", "w") as data_file:
	data_file.write(text)
	data_file.close()
with open("system/model_schema.json") as data_file:
	model_schema = json.load(data_file)

		
with open("system/json_schema.json") as data_file:
	json_schema = json.load(data_file)

		
with open("system/simbiotics_library.json") as data_file:
	the_library = json.load(data_file)
	
	
with open("examples/models/1_aggregation.json") as data_file:
	the_model = json.load(data_file)
	
validator = JSONValidator()
validator.validateLibrary(the_library, json_schema)
validator.validateModel(the_model, model_schema)
validator.validateModelBindings(the_model)

