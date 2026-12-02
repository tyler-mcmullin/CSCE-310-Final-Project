"""Seeds MongoDB `books` collection with sample data."""
import os
from pathlib import Path

from dotenv import load_dotenv
from pymongo import ASCENDING, MongoClient

load_dotenv(Path(__file__).resolve().parents[2] / ".env")

HOST = os.getenv("MONGO_HOST", "127.0.0.1")
PORT = int(os.getenv("MONGO_PORT", "27018"))
DB = os.getenv("MONGO_DB", "bookstore")

# (title, author, price, stock)
BOOKS = [
    ("Introduction to Algorithms", "Thomas H. Cormen", 89.99, 12),
    ("Clean Code", "Robert C. Martin", 39.99, 20),
    ("The Pragmatic Programmer", "Andrew Hunt", 44.95, 15),
    ("Design Patterns", "Erich Gamma", 54.99, 10),
    ("Refactoring", "Martin Fowler", 47.50, 8),
    ("Code Complete", "Steve McConnell", 42.00, 9),
    ("Effective Java", "Joshua Bloch", 45.99, 14),
    ("Java: The Complete Reference", "Herbert Schildt", 59.99, 11),
    ("Head First Java", "Kathy Sierra", 38.50, 18),
    ("Fluent Python", "Luciano Ramalho", 55.00, 13),
    ("Python Crash Course", "Eric Matthes", 32.99, 25),
    ("Automate the Boring Stuff with Python", "Al Sweigart", 29.99, 22),
    ("Learning SQL", "Alan Beaulieu", 34.99, 16),
    ("Database System Concepts", "Abraham Silberschatz", 119.00, 6),
    ("Designing Data-Intensive Applications", "Martin Kleppmann", 49.99, 17),
    ("Operating System Concepts", "Abraham Silberschatz", 109.00, 7),
    ("Computer Networking: A Top-Down Approach", "James F. Kurose", 99.00, 9),
    ("Artificial Intelligence: A Modern Approach", "Stuart Russell", 125.00, 5),
    ("The C Programming Language", "Brian W. Kernighan", 52.00, 14),
    ("Structure and Interpretation of Computer Programs", "Harold Abelson", 48.00, 8),
    ("The Mythical Man-Month", "Frederick P. Brooks Jr.", 31.95, 12),
    ("Cracking the Coding Interview", "Gayle Laakmann McDowell", 36.99, 30),
    ("Dune", "Frank Herbert", 9.99, 40),
    ("Neuromancer", "William Gibson", 8.99, 25),
    ("Foundation", "Isaac Asimov", 8.50, 28),
    ("The Hitchhiker's Guide to the Galaxy", "Douglas Adams", 7.99, 35),
    ("1984", "George Orwell", 7.50, 50),
    ("Brave New World", "Aldous Huxley", 8.25, 30),
    ("Fahrenheit 451", "Ray Bradbury", 7.99, 33),
    ("To Kill a Mockingbird", "Harper Lee", 9.50, 45),
    ("The Great Gatsby", "F. Scott Fitzgerald", 8.00, 42),
    ("Pride and Prejudice", "Jane Austen", 6.99, 38),
    ("Moby-Dick", "Herman Melville", 10.50, 20),
    ("The Catcher in the Rye", "J.D. Salinger", 8.75, 27),
    ("The Hobbit", "J.R.R. Tolkien", 11.99, 48),
    ("The Fellowship of the Ring", "J.R.R. Tolkien", 12.99, 36),
    ("Harry Potter and the Sorcerer's Stone", "J.K. Rowling", 10.99, 55),
    ("A Game of Thrones", "George R.R. Martin", 12.50, 32),
    ("The Name of the Wind", "Patrick Rothfuss", 11.50, 24),
    ("Sapiens", "Yuval Noah Harari", 18.99, 29),
    ("Thinking, Fast and Slow", "Daniel Kahneman", 16.99, 21),
    ("Atomic Habits", "James Clear", 17.50, 44),
    ("The Lean Startup", "Eric Ries", 19.99, 15),
    ("Educated", "Tara Westover", 15.99, 26),
    ("A Brief History of Time", "Stephen Hawking", 14.99, 19),
    ("Cosmos", "Carl Sagan", 15.50, 17),
    ("The Selfish Gene", "Richard Dawkins", 13.99, 12),
    ("Silent Spring", "Rachel Carson", 12.00, 10),
    ("The Art of War", "Sun Tzu", 6.50, 40),
    ("Meditations", "Marcus Aurelius", 7.25, 31),
]


def main():
    client = MongoClient(HOST, PORT, serverSelectionTimeoutMS=5000)
    db = client[DB]

    db.books.drop()
    db.reviews.drop()

    docs = [
        {
            "title": t,
            "author": a,
            "price": p,
            "stock": s,
            "avg_rating": 0.0,
            "rating_count": 0,
        }
        for t, a, p, s in BOOKS
    ]
    db.books.insert_many(docs)

    db.books.create_index([("title", ASCENDING)])
    db.books.create_index([("author", ASCENDING)])
    db.reviews.create_index([("book_id", ASCENDING)])
    db.reviews.create_index([("book_id", ASCENDING), ("user_id", ASCENDING)], unique=True)

    print(f"Seeded {len(docs)} books into {DB}.books on {HOST}:{PORT}")


if __name__ == "__main__":
    main()
