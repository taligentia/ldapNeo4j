package test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.neo4j.driver.Record;

public class Statements {
	final String base;
	final private List<Statement> statements;
	
	public Statements(String base) {
		this.base = base;
		this.statements = new ArrayList<Statements.Statement>();
	}
	
    public Statements() {
      this(null);
  }
  
	public String getBase() {
		return base;
	}

	public List<Statement> getStatements() {
		return statements;
	}

    public Statements add( Statements _statements ) {
      statements.addAll(_statements.getStatements());
      return this;
    }

	public Statements add( String statement,Map<String,Object> parameters,boolean result ) {
		statements.add(new Statement(statement,parameters,result));
		return this;
	}

	public Statements add( String statement,boolean result ) {
	  return add(statement,new HashMap<String, Object>(),result);
	}
	
	public Statements add( String statement,Map<String,Object> parameters) {
		return add(statement,parameters,false);
	}
	
    public Statements add( String statement ) {
      return add(statement,new HashMap<String, Object>());
    }
    
	public String toString() {
		StringBuffer st = new StringBuffer();
		for( Statement statement : statements )
			st.append(statement.getStatement()).append(",");
		st.delete(st.length() -1, st.length());
		return st.toString();
	}
	
	public class Statement {
		final String statement;
		final boolean result;
		final  Map<String,Object> parameters;
		private List<Record> records;

		Statement(String statement,Map<String,Object> parameters,boolean result ) {
          this.statement = statement;
          this.parameters = parameters;
			this.result = result;
		}

		public String getStatement() {
			return statement;
		}

		public Map<String, Object> getParameters() {
		  return parameters;
        }

        public List<Record> getRecords() {
			return records;
		}

		public void setRecords(List<Record> records) {
			this.records = records;
		}

		public boolean isResult() {
			return result;
		}

	}
}
