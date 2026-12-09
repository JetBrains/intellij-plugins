import Link from 'next/link'

export default function Home() {
  return (
    <ul>
      <li><Link href="/post/[id]">Post</Link></li>
      <li><Link href="/post/[id]/[comment]">Comment</Link></li>
      <li><Link href="/post/first/first-comment">First comment</Link></li>
    </ul>
  )
}
