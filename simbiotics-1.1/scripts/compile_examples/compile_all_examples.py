import subprocess
import os
import errno   
import sys
import commands
import json

sys.path.insert(0, 'scripts/analysis/')
sys.path.insert(0, 'scripts/rendering/')
from machine import * 
from file_grabber import * 
from formatter import *

class Example(object):
	def __init__(self, model_path, model_name, description):
		self.model_file = model_path+"."+model_name
		self.model_name = model_name
		self.description = description
				
class SimbioticsExamples(object):	
	path_to_simbiotics = ""
	
	def __init__(self, examples=[]):
		self.examples = examples

	def loadExamples(self, library_file):                    
		with open(library_file) as data_file:
			the_tree = json.load(data_file)
			the_tree = self.getEntryFrom("example_models", the_tree)
			
			items = the_tree.get("data")
			for item in items:
				example_id = item.get("id").encode("utf-8")
				java_model = item.get("data").encode("utf-8")
				self.examples.append(Example("simbiotics.examples", java_model, example_id))
			
	def compileExample(self, example):
		exec_line = "java -jar "+str(self.path_to_simbiotics)+"simbiotics.jar -config examples/configs/compile_examples.json -model "+example.model_file
		self.child = subprocess.call([exec_line], shell=True, stdout=open('stdout.txt', 'wb'), stderr=open('stderr.txt', 'wb'))
		print "-----> Successfully compiled [ examples/models/"+example.description+".json ]\n"
			
	def compileAllExamples(self):
		print "Simbiotics Example Compiler - Compiling all examples"
		for example in self.examples:
			print "-> compiling ["+example.model_file+"]"
			#print "---> Description: " + example.description
			self.compileExample(example)
		
	def getEntryFrom(self, key, the_tree):
		if not key:
			return
		key = key.encode("utf-8")
		tokens = key.split("/")
		length = len(tokens)
		if not isinstance(the_tree, dict):
			print "GetEntryFrom error ! The tree object is not a dictionary, returning an empty dictionary"
			return {}
		tree_data = the_tree["data"];
		return self.getCollectionEntry(tree_data, tokens, 0)
	
	def getCollectionEntry(self, root, path, depth):
		if root == None:
			print "GetCollectionEntry error ! The root is null"
			return []
			
		for i in range(len(root)):
			target = path[depth]
            
			inter = root[i]
			if len(inter) == 0:
				continue

			if(inter["id"] == target):
				if not "data" in inter:
					continue
				root = inter["data"]
				if target == path[len(path)-1]:
					return inter
				else:
					return self.getCollectionEntry(root, path, depth+1)	
                    
compiler = SimbioticsExamples()
compiler.loadExamples("system/simbiotics_library.json")
compiler.compileAllExamples()
	



