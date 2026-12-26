import pickle
import pandas as pd
from flask import Flask, request, render_template

app = Flask(__name__)

with open("loan_models.pkl", "rb") as f:
    models = pickle.load(f)

@app.route("/", methods=["GET", "POST"])
def home():
    status = grade = None

    if request.method == "POST":
        applicant = {
            "person_age": int(request.form["person_age"]),
            "person_income": float(request.form["person_income"]),
            "person_home_ownership": request.form["person_home_ownership"],
            "person_emp_length": float(request.form["person_emp_length"]),
            "loan_intent": request.form["loan_intent"],
            "loan_amnt": float(request.form["loan_amnt"]),
            "loan_int_rate": float(request.form["loan_int_rate"]),
            "cb_person_default_on_file": request.form["cb_person_default_on_file"],
            "cb_person_cred_hist_length": int(request.form["cb_person_cred_hist_length"])
        }

        row = pd.DataFrame([applicant])
        row["loan_percent_income"] = row["loan_amnt"] / row["person_income"]
        row = row[models["loan_status"].feature_names_in_]

        status = "Defaulter" if models["loan_status"].predict(row)[0] == 1 else "Not a defaulter"
        grade = models["loan_grade"].predict(row)[0]

    return render_template("index.html", status=status, grade=grade)

if __name__ == "__main__":
    app.run(debug=True)